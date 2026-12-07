package com.bladeflow.agenda.infra;

import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.MotivoCancelamento;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.dominio.Status;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

    /** Todos os agendamentos do cliente, do mais recente para o mais antigo (ficha na recepção). */
    @Query(
            "select a from Agendamento a where a.clienteId = :cliente order by a.inicio desc, a.id desc")
    Page<Agendamento> todosDoCliente(@Param("cliente") long cliente, Pageable pagina);

    /**
     * Transição condicional (ADR-0012): muda só se o status atual estiver em {@code esperados}.
     *
     * @return 1 se mudou; 0 se outro pedido (ou o job) já mudou antes
     */
    @Modifying(flushAutomatically = true)
    @Query(
            "update Agendamento a set a.status = :novo where a.id = :id"
                    + " and a.status in :esperados")
    int mudarStatus(
            @Param("id") long id,
            @Param("esperados") Collection<Status> esperados,
            @Param("novo") Status novo);

    /** Cancelamento condicional, com quem, quando, a origem e o motivo (SPEC 4.3). */
    @Modifying(flushAutomatically = true)
    @Query(
            "update Agendamento a set a.status = com.bladeflow.agenda.dominio.Status.CANCELADO,"
                    + " a.canceladoPor = :quem, a.canceladoEm = :quando,"
                    + " a.origemCancelamento = :origem, a.motivoCancelamento = :motivo"
                    + " where a.id = :id and a.status in :esperados")
    int cancelar(
            @Param("id") long id,
            @Param("esperados") Collection<Status> esperados,
            @Param("quem") long quem,
            @Param("quando") Instant quando,
            @Param("origem") Origem origem,
            @Param("motivo") MotivoCancelamento motivo);

    /** Agendamentos ativos do barbeiro que ainda não começaram, por início (P12, P14). */
    @Query(
            "select a from Agendamento a where a.barbeiroId = :barbeiro"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.inicio > :agora order by a.inicio, a.id")
    List<Agendamento> futurosDoBarbeiro(
            @Param("barbeiro") long barbeiro, @Param("agora") Instant agora);

    /** Troca o barbeiro, só se ainda for o de origem e estiver ativo (ADR-0012). */
    @Modifying(flushAutomatically = true)
    @Query(
            "update Agendamento a set a.barbeiroId = :novo, a.semPreferencia = true"
                    + " where a.id = :id and a.barbeiroId = :origem"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO")
    int redistribuir(@Param("id") long id, @Param("origem") long origem, @Param("novo") long novo);

    /** Sem destino: fica sem barbeiro e entra nas pendências (SPEC 4.1). */
    @Modifying(flushAutomatically = true)
    @Query(
            "update Agendamento a set a.barbeiroId = null, a.semPreferencia = true"
                    + " where a.id = :id and a.barbeiroId = :origem"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO")
    int deixarSemBarbeiro(@Param("id") long id, @Param("origem") long origem);

    /** Atribuição pela recepção: só se ainda estiver sem barbeiro. */
    @Modifying(flushAutomatically = true)
    @Query(
            "update Agendamento a set a.barbeiroId = :novo where a.id = :id"
                    + " and a.barbeiroId is null"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO")
    int atribuir(@Param("id") long id, @Param("novo") long novo);

    /** Pendência "sem barbeiro": ativos sem barbeiro, por início (unidade nula = todas). */
    @Query(
            "select a from Agendamento a where a.barbeiroId is null"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and (:unidade is null or a.unidadeId = :unidade)"
                    + " order by a.inicio, a.id")
    List<Agendamento> semBarbeiro(@Param("unidade") Long unidade);

    @Query(
            "select count(a) from Agendamento a where a.barbeiroId is null"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and (:unidade is null or a.unidadeId = :unidade)")
    long contarSemBarbeiro(@Param("unidade") Long unidade);

    /** Pendência "não atualizado" (P01): o job marcou e a recepção ainda não corrigiu. */
    @Query(
            value =
                    "select a from Agendamento a"
                            + " where a.status = com.bladeflow.agenda.dominio.Status.NAO_ATUALIZADO"
                            + " and (:unidade is null or a.unidadeId = :unidade)"
                            + " order by a.inicio, a.id",
            countQuery =
                    "select count(a) from Agendamento a"
                            + " where a.status = com.bladeflow.agenda.dominio.Status.NAO_ATUALIZADO"
                            + " and (:unidade is null or a.unidadeId = :unidade)")
    Page<Agendamento> naoAtualizados(@Param("unidade") Long unidade, Pageable pagina);

    /**
     * Pendência "sem pagamento" (SPEC 4.5, P39): concluídos com valor devido e sem pagamento
     * válido, paginada. Lê a tabela {@code pagamento} só para filtrar, como o relatório (ADR-0026).
     */
    String SEM_PAGAMENTO =
            """
            FROM agendamento a
            WHERE a.status = 'CONCLUIDO'
              AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_id = :unidade)
              AND COALESCE((SELECT sum(i.preco_snapshot) FROM agendamento_item i
                            WHERE i.agendamento_id = a.id AND i.saldo_ciclo_id IS NULL), 0)
                  > a.desconto
              AND NOT EXISTS (SELECT 1 FROM pagamento p
                              WHERE p.agendamento_id = a.id AND p.anulado_em IS NULL)
            """;

    @Query(
            value = "SELECT a.* " + SEM_PAGAMENTO + " ORDER BY a.inicio, a.id",
            countQuery = "SELECT count(*) " + SEM_PAGAMENTO,
            nativeQuery = true)
    Page<Agendamento> semPagamento(@Param("unidade") Long unidade, Pageable pagina);

    @Query(value = "SELECT count(*) " + SEM_PAGAMENTO, nativeQuery = true)
    long contarSemPagamento(@Param("unidade") Long unidade);

    /** Soma dos valores devidos de toda a pendência (não só da página). */
    @Query(
            value =
                    "SELECT COALESCE(sum(COALESCE((SELECT sum(i.preco_snapshot)"
                            + " FROM agendamento_item i WHERE i.agendamento_id = a.id"
                            + " AND i.saldo_ciclo_id IS NULL), 0) - a.desconto), 0) "
                            + SEM_PAGAMENTO,
            nativeQuery = true)
    BigDecimal aReceber(@Param("unidade") Long unidade);

    /** Agendamentos ativos do cliente que usam a assinatura e ainda não terminaram (P38). */
    @Query(
            "select count(a) from Agendamento a where a.clienteId = :cliente"
                    + " and a.assinaturaId is not null"
                    + " and a.status = com.bladeflow.agenda.dominio.Status.AGENDADO"
                    + " and a.fim > :agora")
    long futurosComAssinatura(@Param("cliente") long cliente, @Param("agora") Instant agora);
}
