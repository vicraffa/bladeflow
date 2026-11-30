package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.BarbeiroDoAgendamentoAlterado;
import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.Status;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pendência "sem barbeiro" (SPEC 4.1, P36): lista, opções e atribuição pela recepção. A atribuição
 * mantém o preço gravado e o crédito, não pede a antecedência de 1 h e só vale para um barbeiro
 * livre da unidade que faça todos os serviços. Cancelar é pela rota de cancelamento (barbearia).
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
public class SemBarbeiro {

    private static final Logger log = LoggerFactory.getLogger(SemBarbeiro.class);
    static final String ATRIBUIDO = "AGENDAMENTO_ATRIBUIDO";

    /**
     * @param barbeiroAnteriorId de quem era (nulo se não houver registro)
     * @param motivo REALOCACAO, INATIVACAO, BLOQUEIO ou JORNADA
     */
    public record Pendencia(
            AgendamentoVisto agendamento,
            Long barbeiroAnteriorId,
            String barbeiroAnteriorNome,
            String motivo) {}

    public record BarbeiroLivre(long id, String nome, int atendimentosNoDia) {}

    public record ForaDaLista(long id, String nome, String porque) {}

    public record Opcoes(List<BarbeiroLivre> livres, List<ForaDaLista> foraDaLista) {}

    private final AgendamentoRepository agendamentos;
    private final CatalogoDaAgenda catalogo;
    private final DestinoNaUnidade destino;
    private final VistaDoAgendamento vista;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final EntityManager entidades;

    SemBarbeiro(
            AgendamentoRepository agendamentos,
            CatalogoDaAgenda catalogo,
            DestinoNaUnidade destino,
            VistaDoAgendamento vista,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            EntityManager entidades) {
        this.agendamentos = agendamentos;
        this.catalogo = catalogo;
        this.destino = destino;
        this.vista = vista;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.entidades = entidades;
    }

    @Transactional(readOnly = true)
    public List<Pendencia> pendencias(Long unidadeId) {
        List<AgendamentoVisto> vistos = vista.montar(agendamentos.semBarbeiro(unidadeId), true);
        Set<Long> anteriores = new HashSet<>();
        List<Pendencia> sem =
                vistos.stream()
                        .map(a -> {
                            var registro =
                                    auditoria.ultimoDepois(
                                            "agendamento",
                                            a.id(),
                                            AgendaFuturaDoBarbeiro.SEM_BARBEIRO);
                            Long anterior =
                                    registro.map(d -> d.path("barbeiroAnteriorId"))
                                            .filter(n -> n.isNumber())
                                            .map(n -> n.asLong())
                                            .orElse(null);
                            if (anterior != null) {
                                anteriores.add(anterior);
                            }
                            return new Pendencia(
                                    a,
                                    anterior,
                                    null,
                                    registro.map(d -> d.path("motivo").asString()).orElse(null));
                        })
                        .toList();
        Map<Long, String> nomes = catalogo.nomesDosBarbeiros(anteriores);
        return sem.stream()
                .map(p ->
                        new Pendencia(
                                p.agendamento(),
                                p.barbeiroAnteriorId(),
                                p.barbeiroAnteriorId() == null
                                        ? null
                                        : nomes.get(p.barbeiroAnteriorId()),
                                p.motivo()))
                .toList();
    }

    /** Os livres que fazem todos os serviços e, à parte, quem ficou de fora e por quê. */
    @Transactional(readOnly = true)
    public Opcoes opcoes(long agendamentoId) {
        Agendamento agendamento = semBarbeiro(agendamentoId);
        DestinoNaUnidade.Opcoes opcoes = destino.opcoes(agendamento, Instant.EPOCH);
        Set<Long> livres = new HashSet<>();
        opcoes.livres().forEach(c -> livres.add(c.id()));
        List<ForaDaLista> fora =
                new java.util.ArrayList<>(
                        opcoes.candidatos().stream()
                                .filter(c -> !livres.contains(c.id()))
                                .map(c -> new ForaDaLista(c.id(), c.barbeiro().nome(), "OCUPADO"))
                                .toList());
        opcoes.dia()
                .deFora()
                .forEach(d -> fora.add(new ForaDaLista(d.id(), d.nome(), "NAO_FAZ_O_SERVICO")));
        return new Opcoes(
                opcoes.livres().stream()
                        .map(c -> new BarbeiroLivre(c.id(), c.barbeiro().nome(), c.ativosNoDia()))
                        .toList(),
                List.copyOf(fora));
    }

    @Transactional
    public long atribuir(long agendamentoId, Long barbeiroId, UsuarioAutenticado usuario) {
        if (barbeiroId == null) {
            throw new EntradaInvalidaException("barbeiroId", "Escolha o barbeiro.");
        }
        Agendamento agendamento =
                agendamentos.findById(agendamentoId).orElseThrow(SemBarbeiro::naoEncontrado);
        if (Objects.equals(agendamento.getBarbeiroId(), barbeiroId)) {
            return agendamentoId;
        }
        exigirSemBarbeiro(agendamento);
        catalogo.travarBarbeiros(List.of(barbeiroId));
        DestinoNaUnidade.Opcoes opcoes = destino.opcoes(agendamento, Instant.EPOCH);
        if (opcoes.candidatos().stream().noneMatch(c -> c.id() == barbeiroId)) {
            throw new RegraNegocioException(
                    "BARBEIRO_INDISPONIVEL",
                    "Este barbeiro não está na unidade ou não faz todos os serviços.");
        }
        if (opcoes.livres().stream().noneMatch(c -> c.id() == barbeiroId)) {
            throw new ConflitoException(
                    "HORARIO_INDISPONIVEL", "Este barbeiro não está livre nesse horário.");
        }
        int mudou = agendamentos.atribuir(agendamentoId, barbeiroId);
        entidades.refresh(agendamento);
        if (mudou == 0) {
            if (Objects.equals(agendamento.getBarbeiroId(), barbeiroId)) {
                return agendamentoId;
            }
            throw jaResolvido();
        }
        auditoria.registrar(
                "agendamento",
                agendamentoId,
                ATRIBUIDO,
                Map.of("semBarbeiro", true),
                Map.of("barbeiroId", barbeiroId),
                null,
                usuario.usuarioId());
        eventos.publishEvent(
                new BarbeiroDoAgendamentoAlterado(agendamentoId, agendamento.getClienteId()));
        log.info("agendamento atribuido id={} barbeiro={}", agendamentoId, barbeiroId);
        return agendamentoId;
    }

    private Agendamento semBarbeiro(long id) {
        Agendamento agendamento = agendamentos.findById(id).orElseThrow(SemBarbeiro::naoEncontrado);
        exigirSemBarbeiro(agendamento);
        return agendamento;
    }

    private static void exigirSemBarbeiro(Agendamento agendamento) {
        if (agendamento.getBarbeiroId() != null || agendamento.getStatus() != Status.AGENDADO) {
            throw jaResolvido();
        }
    }

    private static RegraNegocioException jaResolvido() {
        return new RegraNegocioException(
                "STATUS_INVALIDO", "Este agendamento já tem barbeiro ou não está mais ativo.");
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Agendamento não encontrado.");
    }
}
