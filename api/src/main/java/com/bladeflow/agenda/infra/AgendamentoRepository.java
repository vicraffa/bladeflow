package com.bladeflow.agenda.infra;

import com.bladeflow.agenda.dominio.Agendamento;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    /** Agendamentos ativos dos barbeiros que tocam {@code [de, ate)} (SPEC 6.2). */
    @Query(
            "select a from Agendamento a where a.barbeiroId in :barbeiros"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.inicio < :ate and a.fim > :de")
    List<Agendamento> ativosDosBarbeiros(
            @Param("barbeiros") Collection<Long> barbeiros,
            @Param("de") Instant de,
            @Param("ate") Instant ate);

    /** A conta já tem agendamento ativo que se sobrepõe a {@code [de, ate)}? */
    @Query(
            "select count(a) > 0 from Agendamento a where a.clienteId = :cliente"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.inicio < :ate and a.fim > :de")
    boolean contaOcupada(
            @Param("cliente") long cliente, @Param("de") Instant de, @Param("ate") Instant ate);

    /** Agenda do período, filtrável por unidade e barbeiro (nulo = todos). */
    @Query(
            "select a from Agendamento a where a.inicio < :ate and a.fim > :de"
                    + " and (:unidade is null or a.unidadeId = :unidade)"
                    + " and (:barbeiro is null or a.barbeiroId = :barbeiro)"
                    + " order by a.inicio, a.id")
    List<Agendamento> doPeriodo(
            @Param("de") Instant de,
            @Param("ate") Instant ate,
            @Param("unidade") Long unidade,
            @Param("barbeiro") Long barbeiro);

    /** Próximos do cliente: ativos que ainda não terminaram, do mais cedo para o mais tarde. */
    @Query(
            "select a from Agendamento a where a.clienteId = :cliente"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.fim > :agora order by a.inicio asc, a.id asc")
    Page<Agendamento> proximosDoCliente(
            @Param("cliente") long cliente, @Param("agora") Instant agora, Pageable pagina);

    /** Histórico do cliente: todo o resto, do mais recente para o mais antigo. */
    @Query(
            "select a from Agendamento a where a.clienteId = :cliente"
                    + " and not (a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.fim > :agora) order by a.inicio desc, a.id desc")
    Page<Agendamento> historicoDoCliente(
            @Param("cliente") long cliente, @Param("agora") Instant agora, Pageable pagina);
}
