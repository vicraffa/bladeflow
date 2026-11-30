package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.DiaDaReserva.Candidato;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.Dia;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.Agendamento.ItemReservado;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.assinatura.CreditosDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.ServicoDaAgenda;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.Idempotencia;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reserva avulsa pelo app ou pelo painel (SPEC 4.1, 6.2; ADR-0011, ADR-0012, ADR-0021). Numa
 * transação só: chave de idempotência → trava do cliente → trava dos barbeiros (id crescente) →
 * confere de novo o horário e a conta → grava com auditoria. Os {@code EXCLUDE} da V2 são a
 * garantia final.
 */
@Service
public class CriarAgendamento {

    private static final Logger log = LoggerFactory.getLogger(CriarAgendamento.class);
    static final String OPERACAO = "criar-agendamento";

    public record Pedido(
            Long unidadeId,
            List<Long> servicoIds,
            Long barbeiroId,
            Instant inicio,
            Long clienteId,
            boolean encaixe,
            boolean confirmoEncaixe,
            boolean avulso) {

        /** Reserva normal, sem encaixe. */
        public Pedido(
                Long unidadeId,
                List<Long> servicoIds,
                Long barbeiroId,
                Instant inicio,
                Long clienteId) {
            this(unidadeId, servicoIds, barbeiroId, inicio, clienteId, false, false, false);
        }
    }

    /** O que define o pedido para a idempotência (com o cliente e a origem já resolvidos). */
    record Canonico(
            long unidadeId,
            List<Long> servicoIds,
            Long barbeiroId,
            String inicio,
            long clienteId,
            Origem origem,
            boolean encaixe,
            boolean confirmoEncaixe,
            boolean avulso) {}

    private final DiaDaReserva dia;
    private final CatalogoDaAgenda catalogo;
    private final AgendamentoRepository agendamentos;
    private final Idempotencia idempotencia;
    private final Auditoria auditoria;
    private final RandomGenerator sorteio;
    private final CreditosDaAgenda creditos;
    private final Clock relogio;

    CriarAgendamento(
            DiaDaReserva dia,
            CatalogoDaAgenda catalogo,
            AgendamentoRepository agendamentos,
            Idempotencia idempotencia,
            Auditoria auditoria,
            RandomGenerator sorteioDaAgenda,
            CreditosDaAgenda creditos,
            Clock relogio) {
        this.dia = dia;
        this.catalogo = catalogo;
        this.agendamentos = agendamentos;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
        this.sorteio = sorteioDaAgenda;
        this.creditos = creditos;
        this.relogio = relogio;
    }

    /**
     * @return o id do agendamento criado, ou do já criado com a mesma chave e o mesmo corpo
     */
    @Transactional
    public long executar(Pedido pedido, UUID chave, UsuarioAutenticado usuario) {
        Origem origem = usuario.canal() == Canal.APP ? Origem.APP : Origem.PAINEL;
        long clienteId = cliente(pedido, origem, usuario);
        if (pedido.encaixe()) {
            exigirEncaixePeloPainel(pedido, origem);
        }
        if (pedido.avulso() && origem != Origem.PAINEL) {
            throw new RegraNegocioException(
                    "AVULSO_SO_NO_PAINEL",
                    "Só a recepção agenda como avulso. Fale com a barbearia.");
        }
        if (pedido.unidadeId() == null) {
            throw new EntradaInvalidaException("unidadeId", "Escolha a unidade.");
        }
        long unidadeId = pedido.unidadeId();
        Instant inicio = inicioNaGrade(pedido.inicio());

        // A repetição com a mesma chave devolve o já criado antes de qualquer outra conferência:
        // o horário pode já estar dentro da antecedência quando o app tenta de novo.
        String hash = null;
        if (chave != null) {
            hash =
                    idempotencia.hash(
                            new Canonico(
                                    unidadeId,
                                    pedido.servicoIds(),
                                    pedido.barbeiroId(),
                                    inicio.toString(),
                                    clienteId,
                                    origem,
                                    pedido.encaixe(),
                                    pedido.confirmoEncaixe(),
                                    pedido.avulso()));
            Optional<Long> existente =
                    idempotencia.travarEProcurar(usuario.usuarioId(), chave, OPERACAO, hash);
            if (existente.isPresent()) {
                return existente.get();
            }
        }

        dia.exigirUnidade(unidadeId);
        List<ServicoDaAgenda> servicos = dia.servicos(pedido.servicoIds());
        if (!pedido.encaixe()) {
            exigirAntecedencia(inicio);
        }
        LocalDate data = LocalDate.ofInstant(inicio, Fuso.SAO_PAULO);
        dia.exigirHorizonte(data);

        if (!catalogo.travarCliente(clienteId)) {
            throw new NaoEncontradoException("Cliente não encontrado.");
        }
        Dia antes = dia.montar(unidadeId, data, servicos);
        if (pedido.barbeiroId() != null) {
            if (!dia.idsDosCandidatos(antes).contains(pedido.barbeiroId())) {
                throw ConsultarDisponibilidade.barbeiroIndisponivel();
            }
            catalogo.travarBarbeiros(List.of(pedido.barbeiroId()));
        } else {
            catalogo.travarBarbeiros(dia.idsDosCandidatos(antes));
        }

        Dia depois = dia.montar(unidadeId, data, servicos);
        List<Candidato> candidatos =
                pedido.barbeiroId() == null
                        ? depois.candidatos()
                        : depois.candidatos().stream()
                                .filter(c -> c.id() == pedido.barbeiroId())
                                .toList();
        if (pedido.barbeiroId() != null && candidatos.isEmpty()) {
            throw ConsultarDisponibilidade.barbeiroIndisponivel();
        }
        Instant fimPedido = inicio.plusSeconds(depois.duracaoMinutos() * 60L);
        List<String> avisos =
                pedido.encaixe()
                        ? conferirEncaixe(candidatos.getFirst(), depois, inicio, fimPedido, pedido)
                        : List.of();
        List<Candidato> livres =
                candidatos.stream()
                        .filter(c ->
                                pedido.encaixe()
                                        ? !Horarios.toca(c.agendados(), inicio, fimPedido)
                                        : Horarios.livre(
                                                inicio,
                                                data,
                                                c.janela(),
                                                c.ocupados(),
                                                depois.duracaoMinutos(),
                                                depois.minimo()))
                        .toList();
        Candidato escolhido =
                EscolhaDeBarbeiro.escolher(livres, Candidato::ativosNoDia, sorteio)
                        .orElseThrow(() ->
                                new ConflitoException(
                                        "HORARIO_INDISPONIVEL",
                                        "Este horário não está mais livre. Escolha outro."));

        Instant fim = inicio.plusSeconds(depois.duracaoMinutos() * 60L);
        if (agendamentos.contaOcupada(clienteId, inicio, fim)) {
            throw new ConflitoException(
                    "AGENDAMENTO_SOBREPOSTO_CONTA",
                    "O cliente já tem um horário marcado nesse período.");
        }

        Credito credito =
                pedido.avulso() ? Credito.AVULSO : reservarCredito(clienteId, data, servicos);
        Agendamento agendamento =
                agendamentos.save(
                        Agendamento.reservar(
                                pedido.encaixe(),
                                unidadeId,
                                clienteId,
                                escolhido.id(),
                                pedido.barbeiroId() == null,
                                inicio,
                                servicos.stream()
                                        .map(s ->
                                                new ItemReservado(
                                                        s.id(),
                                                        escolhido.barbeiro().precos().get(s.id()),
                                                        s.duracaoMinutos(),
                                                        credito.saldos().get(s.id())))
                                        .toList(),
                                origem,
                                usuario.usuarioId(),
                                Instant.now(relogio),
                                credito.assinaturaId()));
        auditoria.registrar(
                "agendamento",
                agendamento.getId(),
                "AGENDAMENTO_CRIADO",
                null,
                retrato(agendamento, avisos),
                null,
                usuario.usuarioId());
        if (chave != null) {
            idempotencia.registrar(usuario.usuarioId(), chave, OPERACAO, hash, agendamento.getId());
        }
        log.info(
                "agendamento criado id={} origem={} semPreferencia={}",
                agendamento.getId(),
                origem,
                agendamento.isSemPreferencia());
        return agendamento.getId();
    }

    /** App: sempre o cliente da própria conta. Painel: o cliente escolhido pela recepção. */
    private long cliente(Pedido pedido, Origem origem, UsuarioAutenticado usuario) {
        if (origem == Origem.APP) {
            if (!usuario.tem(Perfil.CLIENTE)) {
                throw new AccessDeniedException("só clientes agendam pelo app");
            }
            return catalogo.clienteDoUsuario(usuario.usuarioId())
                    .orElseThrow(() -> new NaoEncontradoException("Cliente não encontrado."));
        }
        if (!usuario.tem(Perfil.ADMIN) && !usuario.tem(Perfil.ATENDENTE)) {
            throw new AccessDeniedException("só a recepção agenda pelo painel");
        }
        if (pedido.clienteId() == null) {
            throw new EntradaInvalidaException("clienteId", "Escolha o cliente.");
        }
        return pedido.clienteId();
    }

    private static Instant inicioNaGrade(Instant inicio) {
        if (inicio == null) {
            throw new EntradaInvalidaException("inicio", "Escolha o horário.");
        }
        if (!Horarios.naGrade(inicio)) {
            throw new EntradaInvalidaException(
                    "inicio", "Use horários de 15 em 15 minutos (ex.: 09:00, 09:15).");
        }
        return inicio;
    }

    private void exigirAntecedencia(Instant inicio) {
        if (inicio.isBefore(Instant.now(relogio).plus(DiaDaReserva.ANTECEDENCIA))) {
            throw new RegraNegocioException(
                    "ANTECEDENCIA_INSUFICIENTE", "Agende com pelo menos 1 hora de antecedência.");
        }
    }

    /** Saldos reservados por serviço (os do plano) e a assinatura; vazio = tudo avulso. */
    record Credito(Long assinaturaId, Map<Long, Long> saldos) {
        static final Credito AVULSO = new Credito(null, Map.of());
    }

    /**
     * Cobertura e reserva (SPEC 4.4, P38): serviço do plano consome 1 crédito por {@code UPDATE}
     * condicional (ilimitado não consome); fora do plano é avulso. No limite de agendamentos
     * futuros com a assinatura → 409. Depois das travas cliente → barbeiros.
     */
    private Credito reservarCredito(
            long clienteId, LocalDate data, List<ServicoDaAgenda> servicos) {
        Optional<CreditosDaAgenda.Cobertura> cobertura = creditos.cobertura(clienteId, data);
        if (cobertura.isEmpty()) {
            return Credito.AVULSO;
        }
        Map<Long, Long> saldos = new LinkedHashMap<>();
        for (ServicoDaAgenda servico : servicos) {
            CreditosDaAgenda.SaldoDoServico saldo = cobertura.get().porServico().get(servico.id());
            if (saldo != null) {
                saldos.put(servico.id(), saldo.saldoId());
            }
        }
        if (saldos.isEmpty()) {
            return Credito.AVULSO;
        }
        if (agendamentos.futurosComAssinatura(clienteId, Instant.now(relogio))
                >= cobertura.get().maxAgendamentosFuturos()) {
            throw new ConflitoException(
                    "LIMITE_AGENDAMENTOS_FUTUROS",
                    "O plano permite até "
                            + cobertura.get().maxAgendamentosFuturos()
                            + " agendamentos futuros. Fale com a barbearia.");
        }
        saldos.values().forEach(creditos::reservar);
        return new Credito(cobertura.get().assinaturaId(), saldos);
    }

    /** Encaixe só pelo painel e com barbeiro escolhido (P13, P35). */
    private static void exigirEncaixePeloPainel(Pedido pedido, Origem origem) {
        if (origem != Origem.PAINEL) {
            throw new RegraNegocioException(
                    "ENCAIXE_SO_NO_PAINEL", "O encaixe é feito só pela recepção, no painel.");
        }
        if (pedido.barbeiroId() == null) {
            throw new EntradaInvalidaException("barbeiroId", "No encaixe, escolha o barbeiro.");
        }
    }

    /**
     * Encaixe (P13): dentro do funcionamento da unidade sempre; fora da jornada ou em bloqueio só
     * com a confirmação de quem cria. Sobreposição com agendamento ativo é conferida à parte e
     * nunca passa.
     *
     * @return os avisos confirmados, para a auditoria
     */
    private static List<String> conferirEncaixe(
            Candidato barbeiro, Dia dia, Instant inicio, Instant fim, Pedido pedido) {
        if (!Horarios.cabe(inicio, fim, dia.data(), dia.funcionamento())) {
            throw new RegraNegocioException(
                    "FORA_DO_FUNCIONAMENTO",
                    "A unidade não está aberta em todo esse horário. Escolha outro.");
        }
        List<String> avisos = new ArrayList<>();
        if (!Horarios.cabe(inicio, fim, dia.data(), barbeiro.janela())) {
            avisos.add("FORA_DA_JORNADA");
        }
        if (Horarios.toca(barbeiro.bloqueios(), inicio, fim)) {
            avisos.add("HORARIO_BLOQUEADO");
        }
        if (!avisos.isEmpty() && !pedido.confirmoEncaixe()) {
            throw new RegraNegocioException(
                    "CONFIRMACAO_NECESSARIA",
                    "O encaixe fica fora da jornada ou num bloqueio do barbeiro. Confirme para seguir.",
                    Map.of("avisos", List.copyOf(avisos)));
        }
        return List.copyOf(avisos);
    }

    private static Map<String, Object> retrato(Agendamento a, List<String> avisos) {
        Map<String, Object> retrato = new LinkedHashMap<>();
        retrato.put("unidadeId", a.getUnidadeId());
        retrato.put("barbeiroId", a.getBarbeiroId());
        retrato.put("clienteId", a.getClienteId());
        retrato.put("inicio", a.getInicio().toString());
        retrato.put("fim", a.getFim().toString());
        retrato.put("semPreferencia", a.isSemPreferencia());
        retrato.put("encaixe", a.isEncaixe());
        retrato.put("assinaturaId", a.getAssinaturaId());
        retrato.put("avisosConfirmados", avisos);
        retrato.put("origem", a.getOrigem().name());
        retrato.put(
                "itens",
                a.getItens().stream()
                        .map(i ->
                                Map.of(
                                        "servicoId", i.getServicoId(),
                                        "preco", i.getPrecoSnapshot().toPlainString(),
                                        "duracaoMinutos", i.getDuracaoSnapshot(),
                                        "coberto", i.isCoberto()))
                        .toList());
        retrato.put("total", a.total().toPlainString());
        return retrato;
    }
}
