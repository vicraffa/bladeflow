package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.AgendamentoCanceladoPelaBarbearia;
import com.bladeflow.agenda.CobrancaDoAgendamento;
import com.bladeflow.agenda.PagamentosDaAgenda;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.MotivoCancelamento;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.dominio.Status;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.agenda.infra.ItensJdbc;
import com.bladeflow.assinatura.CreditosDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cancelamento e mudanças de status (SPEC 4.2, 4.3; P01, P35; ADR-0012, ADR-0022). Toda mudança é
 * um {@code UPDATE ... WHERE status IN (<esperados>)}: auditoria e evento só quando 1 linha muda;
 * repetir a mesma mudança devolve o estado atual, sem efeito. {@code CONCLUIDO}, {@code
 * NAO_COMPARECEU} e {@code CANCELADO} são finais.
 */
@Service
public class MudancasDoAgendamento {

    private static final Logger log = LoggerFactory.getLogger(MudancasDoAgendamento.class);
    static final String CANCELADO = "AGENDAMENTO_CANCELADO";
    static final String STATUS_ALTERADO = "AGENDAMENTO_STATUS_ALTERADO";

    private static final Set<Status> FINAIS =
            EnumSet.of(Status.CONCLUIDO, Status.NAO_COMPARECEU, Status.CANCELADO);
    private static final Set<Status> CANCELAVEIS_PELA_EQUIPE =
            EnumSet.of(Status.AGENDADO, Status.NAO_ATUALIZADO);

    /**
     * @param dentroDoPrazo cancelado com pelo menos a antecedência da unidade
     * @param devolveCredito se o crédito de assinatura volta (devolvido de verdade nos itens
     *     cobertos, P38)
     */
    public record Cancelamento(long agendamentoId, boolean dentroDoPrazo, boolean devolveCredito) {}

    private final AgendamentoRepository agendamentos;
    private final CatalogoDaAgenda catalogo;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final EntityManager entidades;
    private final ItensJdbc itens;
    private final CreditosDaAgenda creditos;
    private final CobrancaDoAgendamento cobranca;
    private final PagamentosDaAgenda pagamentos;
    private final Clock relogio;

    MudancasDoAgendamento(
            AgendamentoRepository agendamentos,
            CatalogoDaAgenda catalogo,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            EntityManager entidades,
            ItensJdbc itens,
            CreditosDaAgenda creditos,
            CobrancaDoAgendamento cobranca,
            PagamentosDaAgenda pagamentos,
            Clock relogio) {
        this.itens = itens;
        this.creditos = creditos;
        this.cobranca = cobranca;
        this.pagamentos = pagamentos;
        this.agendamentos = agendamentos;
        this.catalogo = catalogo;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.entidades = entidades;
        this.relogio = relogio;
    }

    /** Cancelamento pela recepção, com o motivo; "devolver mesmo assim" só do ADMIN. */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Cancelamento cancelarPelaEquipe(
            long id,
            MotivoCancelamento motivo,
            boolean devolverMesmoAssim,
            UsuarioAutenticado usuario) {
        if (motivo == null) {
            throw new EntradaInvalidaException(
                    "motivo", "Informe se o pedido é do cliente ou da barbearia.");
        }
        if (devolverMesmoAssim && !usuario.tem(Perfil.ADMIN)) {
            throw new AccessDeniedException("só o ADMIN devolve o crédito fora do prazo");
        }
        Agendamento agendamento =
                agendamentos.findById(id).orElseThrow(MudancasDoAgendamento::naoEncontrado);
        return cancelar(agendamento, CANCELAVEIS_PELA_EQUIPE, motivo, devolverMesmoAssim, usuario);
    }

    /** Cancelamento pelo app: só os próprios (o de outro é 404) e só antes do início. */
    @Transactional
    @PreAuthorize("hasRole('CLIENTE')")
    public Cancelamento cancelarPeloCliente(long id, UsuarioAutenticado usuario) {
        Optional<Long> cliente = catalogo.clienteDoUsuario(usuario.usuarioId());
        Agendamento agendamento =
                agendamentos
                        .findById(id)
                        .filter(a -> cliente.isPresent() && cliente.get() == a.getClienteId())
                        .orElseThrow(MudancasDoAgendamento::naoEncontrado);
        boolean comecou = !Instant.now(relogio).isBefore(agendamento.getInicio());
        if (agendamento.getStatus() == Status.NAO_ATUALIZADO
                || (agendamento.getStatus() == Status.AGENDADO && comecou)) {
            throw new RegraNegocioException(
                    "JA_COMECOU", "O horário já começou. Fale com a barbearia.");
        }
        return cancelar(
                agendamento,
                EnumSet.of(Status.AGENDADO),
                MotivoCancelamento.CLIENTE,
                false,
                usuario);
    }

    /**
     * Concluir, não compareceu ou cancelar (este pede o motivo). De {@code AGENDADO}, concluir e
     * não compareceu só depois do início; de {@code NAO_ATUALIZADO}, é a correção (P01).
     */
    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public long alterarStatus(
            long id,
            Status novo,
            MotivoCancelamento motivo,
            boolean devolverMesmoAssim,
            UsuarioAutenticado usuario) {
        if (novo == null || !FINAIS.contains(novo)) {
            throw new EntradaInvalidaException(
                    "status", "Use CONCLUIDO, NAO_COMPARECEU ou CANCELADO.");
        }
        if (novo == Status.CANCELADO) {
            return cancelarPelaEquipe(id, motivo, devolverMesmoAssim, usuario).agendamentoId();
        }
        Agendamento agendamento =
                agendamentos.findById(id).orElseThrow(MudancasDoAgendamento::naoEncontrado);
        Status atual = agendamento.getStatus();
        if (atual == novo) {
            return id;
        }
        exigirNaoFinal(atual);
        if (atual == Status.AGENDADO && Instant.now(relogio).isBefore(agendamento.getInicio())) {
            throw new RegraNegocioException(
                    "ANTES_DO_INICIO", "Só dá para marcar depois do início do horário.");
        }
        if (novo == Status.NAO_COMPARECEU) {
            exigirSemPagamento(id);
        }
        // AGENDADO e NAO_ATUALIZADO: se o job virar o status no meio, a correção ainda vale.
        int mudou = agendamentos.mudarStatus(id, CANCELAVEIS_PELA_EQUIPE, novo);
        entidades.refresh(agendamento);
        if (mudou == 0) {
            confirmarRepeticao(agendamento, novo);
            return id;
        }
        auditoria.registrar(
                "agendamento",
                id,
                STATUS_ALTERADO,
                Map.of("status", atual.name()),
                Map.of("status", novo.name()),
                null,
                usuario.usuarioId());
        log.info("agendamento status alterado id={} de={} para={}", id, atual, novo);
        return id;
    }

    private Cancelamento cancelar(
            Agendamento agendamento,
            Set<Status> esperados,
            MotivoCancelamento motivo,
            boolean devolverMesmoAssim,
            UsuarioAutenticado usuario) {
        long id = agendamento.getId();
        if (agendamento.getStatus() == Status.CANCELADO) {
            return jaCancelado(agendamento);
        }
        if (!esperados.contains(agendamento.getStatus())) {
            throw transicaoInvalida();
        }
        exigirSemPagamento(id);
        Instant agora = Instant.now(relogio);
        Origem origem = usuario.canal() == Canal.APP ? Origem.APP : Origem.PAINEL;
        Status antes = agendamento.getStatus();
        int mudou =
                agendamentos.cancelar(id, esperados, usuario.usuarioId(), agora, origem, motivo);
        entidades.refresh(agendamento);
        if (mudou == 0) {
            confirmarRepeticao(agendamento, Status.CANCELADO);
            return jaCancelado(agendamento);
        }
        boolean dentroDoPrazo = dentroDoPrazo(agendamento, agora);
        boolean devolve =
                motivo == MotivoCancelamento.BARBEARIA || dentroDoPrazo || devolverMesmoAssim;
        Map<String, Object> depois = new LinkedHashMap<>();
        depois.put("status", Status.CANCELADO.name());
        depois.put("motivo", motivo.name());
        depois.put("origem", origem.name());
        depois.put("dentroDoPrazo", dentroDoPrazo);
        depois.put("devolverMesmoAssim", devolverMesmoAssim);
        depois.put("devolveCredito", devolve);
        if (devolve) {
            // Condicional nos itens: o mesmo crédito nunca volta duas vezes.
            List<Long> saldos = itens.marcarDevolucao(id, agora);
            saldos.forEach(creditos::devolver);
            depois.put("creditosDevolvidos", saldos.size());
        }
        auditoria.registrar(
                "agendamento",
                id,
                CANCELADO,
                Map.of("status", antes.name()),
                depois,
                null,
                usuario.usuarioId());
        if (motivo == MotivoCancelamento.BARBEARIA) {
            eventos.publishEvent(
                    new AgendamentoCanceladoPelaBarbearia(id, agendamento.getClienteId()));
        }
        log.info(
                "agendamento cancelado id={} motivo={} origem={} devolveCredito={}",
                id,
                motivo,
                origem,
                devolve);
        return new Cancelamento(id, dentroDoPrazo, devolve);
    }

    /** Repetição: relê a decisão gravada na auditoria, sem novo efeito. */
    private Cancelamento jaCancelado(Agendamento agendamento) {
        boolean dentroDoPrazo = dentroDoPrazo(agendamento, agendamento.getCanceladoEm());
        boolean devolve =
                auditoria
                        .ultimoDepois("agendamento", agendamento.getId(), CANCELADO)
                        .map(d -> d.path("devolveCredito").asBoolean())
                        .orElse(
                                agendamento.getMotivoCancelamento() == MotivoCancelamento.BARBEARIA
                                        || dentroDoPrazo);
        return new Cancelamento(agendamento.getId(), dentroDoPrazo, devolve);
    }

    private boolean dentroDoPrazo(Agendamento agendamento, Instant quando) {
        int horas =
                catalogo.unidade(agendamento.getUnidadeId())
                        .map(CatalogoDaAgenda.UnidadeDaAgenda::antecedenciaCancelamentoHoras)
                        .orElse(0);
        return !quando.isAfter(agendamento.getInicio().minus(Duration.ofHours(horas)));
    }

    /** Outro pedido (ou o job) mudou antes: se chegou ao mesmo status, é repetição; senão, 409. */
    private static void confirmarRepeticao(Agendamento agendamento, Status pedido) {
        if (agendamento.getStatus() != pedido) {
            throw transicaoInvalida();
        }
    }

    /**
     * Atendimento pago não vira cancelado nem falta: anula-se o pagamento antes (P39). A trava do
     * agendamento é a mesma do registro de pagamento, então os dois não correm entre si.
     */
    private void exigirSemPagamento(long id) {
        cobranca.travar(id);
        if (!pagamentos.validos(List.of(id)).isEmpty()) {
            throw new ConflitoException(
                    "PAGAMENTO_VALIDO",
                    "Este atendimento tem pagamento registrado. Anule o pagamento antes.");
        }
    }

    private static void exigirNaoFinal(Status atual) {
        if (FINAIS.contains(atual)) {
            throw transicaoInvalida();
        }
    }

    private static RegraNegocioException transicaoInvalida() {
        return new RegraNegocioException(
                "STATUS_INVALIDO",
                "Este agendamento já foi finalizado com outro status e não pode mudar.");
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Agendamento não encontrado.");
    }
}
