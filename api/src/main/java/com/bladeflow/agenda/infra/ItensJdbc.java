package com.bladeflow.agenda.infra;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Itens do agendamento cobertos pela assinatura: devolução e uso por saldo (P38). */
@Repository
public class ItensJdbc {

    /** Reservado e usado de um saldo, contados nos itens. */
    public record Contagem(int reservado, int usado) {}

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    ItensJdbc(JdbcTemplate jdbc, NamedParameterJdbcTemplate nomeado) {
        this.jdbc = jdbc;
        this.nomeado = nomeado;
    }

    /**
     * Marca a devolução nos itens cobertos ainda não devolvidos (condicional: nunca duas vezes).
     *
     * @return os saldos a devolver, um por item
     */
    public List<Long> marcarDevolucao(long agendamentoId, Instant agora) {
        return jdbc.queryForList(
                """
                UPDATE agendamento_item SET credito_devolvido_em = ?
                WHERE agendamento_id = ? AND saldo_ciclo_id IS NOT NULL
                  AND credito_devolvido_em IS NULL
                RETURNING saldo_ciclo_id
                """,
                Long.class,
                Timestamp.from(agora),
                agendamentoId);
    }

    public Map<Long, Contagem> contagemPorSaldo(Collection<Long> saldoIds) {
        Map<Long, Contagem> porSaldo = new HashMap<>();
        if (saldoIds.isEmpty()) {
            return porSaldo;
        }
        nomeado.query(
                """
                SELECT i.saldo_ciclo_id,
                       count(*) FILTER (WHERE a.status IN ('AGENDADO', 'NAO_ATUALIZADO')),
                       count(*) FILTER (WHERE a.status IN ('CONCLUIDO', 'NAO_COMPARECEU')
                                          OR (a.status = 'CANCELADO' AND i.credito_devolvido_em IS NULL))
                FROM agendamento_item i JOIN agendamento a ON a.id = i.agendamento_id
                WHERE i.saldo_ciclo_id IN (:ids)
                GROUP BY i.saldo_ciclo_id
                """,
                new MapSqlParameterSource("ids", saldoIds),
                (RowCallbackHandler)
                        l -> porSaldo.put(l.getLong(1), new Contagem(l.getInt(2), l.getInt(3))));
        return porSaldo;
    }
}
