package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.BarbeiroDoAgendamentoAlterado;
import com.bladeflow.agenda.aplicacao.DiaDaReserva.Candidato;
import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.ItemVisto;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.Horarios;
import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.cadastro.AgendaFutura;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.BarbeiroDoCadastro;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Realocação, inativação, bloqueio e jornada com agenda futura (SPEC 4.1, P12, P14, P36, ADR-0023).
 * Numa transação: trava a unidade de destino e os barbeiros da unidade de origem em id crescente,
 * confere a prévia, aplica a mudança do cadastro e redistribui cada afetado pelo "qualquer um" (sem
 * a antecedência de 1 h), com preço e crédito mantidos. Sem destino, o agendamento fica sem
 * barbeiro e entra nas pendências.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class AgendaFuturaDoBarbeiro implements AgendaFutura {

    private static final Logger log = LoggerFactory.getLogger(AgendaFuturaDoBarbeiro.class);
    static final String REDISTRIBUIDO = "AGENDAMENTO_REDISTRIBUIDO";
    static final String SEM_BARBEIRO = "AGENDAMENTO_SEM_BARBEIRO";

    private final AgendamentoRepository agendamentos;
    private final CatalogoDaAgenda catalogo;
    private final DestinoNaUnidade destino;
    private final VistaDoAgendamento vista;
    private final Auditoria auditoria;
    private final ApplicationEventPublisher eventos;
    private final EntityManager entidades;
    private final RandomGenerator sorteio;
    private final Clock relogio;

    AgendaFuturaDoBarbeiro(
            AgendamentoRepository agendamentos,
            CatalogoDaAgenda catalogo,
            DestinoNaUnidade destino,
            VistaDoAgendamento vista,
            Auditoria auditoria,
            ApplicationEventPublisher eventos,
            EntityManager entidades,
            RandomGenerator sorteioDaAgenda,
            Clock relogio) {
        this.agendamentos = agendamentos;
        this.catalogo = catalogo;
        this.destino = destino;
        this.vista = vista;
        this.auditoria = auditoria;
        this.eventos = eventos;
        this.entidades = entidades;
        this.sorteio = sorteioDaAgenda;
        this.relogio = relogio;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Afetado> afetados(long barbeiroId, Alteracao alteracao) {
        List<Agendamento> lista = filtrar(barbeiro(barbeiroId), alteracao);
        return vista.montar(lista, true).stream().map(AgendaFuturaDoBarbeiro::afetado).toList();
    }

    @Override
    @Transactional
    public <T> T aplicar(
            long barbeiroId,
            Alteracao alteracao,
            List<Long> idsPrevia,
            Supplier<T> mudanca,
            long quem) {
        BarbeiroDoCadastro antes = barbeiro(barbeiroId);
        if (alteracao instanceof Realocacao realocacao) {
            catalogo.travarUnidade(realocacao.unidadeDestinoId());
        }
        List<Long> travar = new ArrayList<>(catalogo.idsDosBarbeirosAtivos(antes.unidadeId()));
        travar.add(barbeiroId);
        catalogo.travarBarbeiros(travar);

        BarbeiroDoCadastro travado = barbeiro(barbeiroId);
        List<Agendamento> afetados = filtrar(travado, alteracao);
        conferirPrevia(afetados, idsPrevia);

        T resultado = mudanca.get();
        Instant agora = Instant.now(relogio);
        String motivo = motivo(alteracao);
        int movidos = 0;
        // A mudança do cadastro pode limpar o contexto (UPDATE com clearAutomatically): cada
        // afetado é relido pelo id antes de redistribuir.
        for (Agendamento afetado : afetados) {
            Agendamento agendamento = agendamentos.findById(afetado.getId()).orElseThrow();
            if (redistribuir(agendamento, barbeiroId, motivo, agora, quem)) {
                movidos++;
            }
        }
        if (!afetados.isEmpty()) {
            log.info(
                    "agenda futura do barbeiro id={} motivo={} afetados={} redistribuidos={}",
                    barbeiroId,
                    motivo,
                    afetados.size(),
                    movidos);
        }
        return resultado;
    }

    /**
     * @return true se foi para outro barbeiro; false se ficou sem barbeiro
     */
    private boolean redistribuir(
            Agendamento agendamento, long origem, String motivo, Instant agora, long quem) {
        DestinoNaUnidade.Opcoes opcoes = destino.opcoes(agendamento, agora);
        Optional<Candidato> escolhido =
                EscolhaDeBarbeiro.escolher(opcoes.livres(), Candidato::ativosNoDia, sorteio);
        long id = agendamento.getId();
        if (escolhido.isPresent()) {
            long novo = escolhido.get().id();
            int mudou = agendamentos.redistribuir(id, origem, novo);
            // O UPDATE não passa pelo contexto: a releitura evita contar o agendamento no
            // barbeiro antigo ao montar o dia do próximo afetado.
            entidades.refresh(agendamento);
            if (mudou == 1) {
                Map<String, Object> depois = new LinkedHashMap<>();
                depois.put("barbeiroId", novo);
                depois.put("semPreferencia", true);
                depois.put("motivo", motivo);
                auditoria.registrar(
                        "agendamento",
                        id,
                        REDISTRIBUIDO,
                        Map.of("barbeiroId", origem),
                        depois,
                        null,
                        quem);
                eventos.publishEvent(
                        new BarbeiroDoAgendamentoAlterado(id, agendamento.getClienteId()));
                return true;
            }
            return false;
        }
        int mudou = agendamentos.deixarSemBarbeiro(id, origem);
        entidades.refresh(agendamento);
        if (mudou == 1) {
            Map<String, Object> depois = new LinkedHashMap<>();
            depois.put("barbeiroId", null);
            depois.put("barbeiroAnteriorId", origem);
            depois.put("motivo", motivo);
            auditoria.registrar(
                    "agendamento",
                    id,
                    SEM_BARBEIRO,
                    Map.of("barbeiroId", origem),
                    depois,
                    null,
                    quem);
        }
        return false;
    }

    private List<Agendamento> filtrar(BarbeiroDoCadastro barbeiro, Alteracao alteracao) {
        List<Agendamento> futuros =
                agendamentos.futurosDoBarbeiro(barbeiro.id(), Instant.now(relogio));
        return switch (alteracao) {
            case Realocacao r -> r.unidadeDestinoId() == barbeiro.unidadeId() ? List.of() : futuros;
            case Inativacao i -> barbeiro.ativo() ? futuros : List.of();
            case Bloqueio b ->
                    b.inicio() == null || b.fim() == null
                            ? List.of()
                            : futuros.stream()
                                    .filter(a ->
                                            a.getInicio().isBefore(b.fim())
                                                    && a.getFim().isAfter(b.inicio()))
                                    .toList();
            case Jornada j -> futuros.stream().filter(a -> !cabeNaJornada(a, j)).toList();
        };
    }

    private boolean cabeNaJornada(Agendamento agendamento, Jornada jornada) {
        LocalDate data = LocalDate.ofInstant(agendamento.getInicio(), Fuso.SAO_PAULO);
        int dia = data.getDayOfWeek().getValue();
        List<Faixa> funcionamento =
                catalogo.funcionamento(agendamento.getUnidadeId(), data).stream()
                        .map(i -> new Faixa(i.inicio(), i.fim()))
                        .toList();
        List<Faixa> doDia =
                jornada.semana().stream()
                        .filter(f -> f.diaSemana() == dia)
                        .map(f -> new Faixa(f.inicio(), f.fim()))
                        .toList();
        return Horarios.cabe(
                agendamento.getInicio(),
                agendamento.getFim(),
                data,
                Horarios.intersecao(funcionamento, doDia));
    }

    /** Lista diferente da prévia (ou sem prévia com afetados): nada é aplicado. */
    private static void conferirPrevia(List<Agendamento> afetados, List<Long> idsPrevia) {
        List<Long> ids = afetados.stream().map(Agendamento::getId).sorted().toList();
        boolean confere =
                idsPrevia == null
                        ? ids.isEmpty()
                        : new HashSet<>(idsPrevia).equals(new HashSet<>(ids));
        if (!confere) {
            throw new RegraNegocioException(
                    "CONFIRMACAO_NECESSARIA",
                    "Os agendamentos afetados mudaram. Veja a lista de novo e confirme.",
                    Map.of("afetados", ids));
        }
    }

    private static String motivo(Alteracao alteracao) {
        return switch (alteracao) {
            case Realocacao r -> "REALOCACAO";
            case Inativacao i -> "INATIVACAO";
            case Bloqueio b -> "BLOQUEIO";
            case Jornada j -> "JORNADA";
        };
    }

    private BarbeiroDoCadastro barbeiro(long id) {
        return catalogo.barbeiro(id)
                .orElseThrow(() -> new NaoEncontradoException("Barbeiro não encontrado."));
    }

    private static Afetado afetado(AgendamentoVisto a) {
        return new Afetado(
                a.id(),
                a.inicio(),
                a.fim(),
                a.clienteId(),
                a.clienteNome(),
                a.itens().stream().map(ItemVisto::nome).toList());
    }
}
