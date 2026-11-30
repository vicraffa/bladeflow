package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.DiaDaReserva.Candidato;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.Dia;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.Agendamento.ItemReservado;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.infra.AgendamentoRepository;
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
            Long clienteId) {}

    /** O que define o pedido para a idempotência (com o cliente e a origem já resolvidos). */
    record Canonico(
            long unidadeId,
            List<Long> servicoIds,
            Long barbeiroId,
            String inicio,
            long clienteId,
            Origem origem) {}

    private final DiaDaReserva dia;
    private final CatalogoDaAgenda catalogo;
    private final AgendamentoRepository agendamentos;
    private final Idempotencia idempotencia;
    private final Auditoria auditoria;
    private final RandomGenerator sorteio;
    private final Clock relogio;

    CriarAgendamento(
            DiaDaReserva dia,
            CatalogoDaAgenda catalogo,
            AgendamentoRepository agendamentos,
            Idempotencia idempotencia,
            Auditoria auditoria,
            RandomGenerator sorteioDaAgenda,
            Clock relogio) {
        this.dia = dia;
        this.catalogo = catalogo;
        this.agendamentos = agendamentos;
        this.idempotencia = idempotencia;
        this.auditoria = auditoria;
        this.sorteio = sorteioDaAgenda;
        this.relogio = relogio;
    }

    /**
     * @return o id do agendamento criado, ou do já criado com a mesma chave e o mesmo corpo
     */
    @Transactional
    public long executar(Pedido pedido, UUID chave, UsuarioAutenticado usuario) {
        Origem origem = usuario.canal() == Canal.APP ? Origem.APP : Origem.PAINEL;
        long clienteId = cliente(pedido, origem, usuario);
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
                                    origem));
            Optional<Long> existente =
                    idempotencia.travarEProcurar(usuario.usuarioId(), chave, OPERACAO, hash);
            if (existente.isPresent()) {
                return existente.get();
            }
        }

        dia.exigirUnidade(unidadeId);
        List<ServicoDaAgenda> servicos = dia.servicos(pedido.servicoIds());
        exigirAntecedencia(inicio);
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
        List<Candidato> livres =
                candidatos.stream()
                        .filter(c ->
                                Horarios.livre(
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

        Agendamento agendamento =
                agendamentos.save(
                        Agendamento.reservar(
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
                                                        s.duracaoMinutos()))
                                        .toList(),
                                origem,
                                usuario.usuarioId(),
                                Instant.now(relogio)));
        auditoria.registrar(
                "agendamento",
                agendamento.getId(),
                "AGENDAMENTO_CRIADO",
                null,
                retrato(agendamento),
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

    private static Map<String, Object> retrato(Agendamento a) {
        return Map.of(
                "unidadeId", a.getUnidadeId(),
                "barbeiroId", a.getBarbeiroId(),
                "clienteId", a.getClienteId(),
                "inicio", a.getInicio().toString(),
                "fim", a.getFim().toString(),
                "semPreferencia", a.isSemPreferencia(),
                "origem", a.getOrigem().name(),
                "itens",
                        a.getItens().stream()
                                .map(i ->
                                        Map.of(
                                                "servicoId", i.getServicoId(),
                                                "preco", i.getPrecoSnapshot().toPlainString(),
                                                "duracaoMinutos", i.getDuracaoSnapshot()))
                                .toList(),
                "total", a.total().toPlainString());
    }
}
