package com.bladeflow.assinatura.infra;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Assinaturas, ciclos e saldos (SPEC 4.4). Toda mudança de status é {@code UPDATE ... WHERE status
 * = <esperado>} (ADR-0012).
 */
@Repository
public class AssinaturasJdbc {

    public record Assinatura(
            long id,
            long clienteId,
            long planoId,
            String status,
            LocalDate dataBase,
            Instant cancelamentoAgendadoEm,
            Long cancelamentoAgendadoPor,
            Instant canceladaEm) {

        public boolean cancelamentoAgendado() {
            return cancelamentoAgendadoEm != null;
        }
    }

    public record Ciclo(
            long id,
            long assinaturaId,
            int numero,
            LocalDate inicio,
            LocalDate fim,
            BigDecimal precoPago) {}

    /** {@code total} nulo = ilimitado. */
    public record Saldo(long id, long cicloId, long servicoId, Integer total, int usada) {}

    private static final String COLUNAS =
            "id, cliente_id, plano_id, status, data_base, cancelamento_agendado_em,"
                    + " cancelamento_agendado_por, cancelada_em";

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    AssinaturasJdbc(JdbcTemplate jdbc, NamedParameterJdbcTemplate nomeado) {
        this.jdbc = jdbc;
        this.nomeado = nomeado;
    }

    public Optional<Assinatura> porId(long id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM assinatura WHERE id = ?",
                        AssinaturasJdbc::assinatura,
                        id)
                .stream()
                .findFirst();
    }

    /** Trava a linha da assinatura até o fim da transação. */
    public Optional<Assinatura> travar(long id) {
        return jdbc
                .query(
                        "SELECT " + COLUNAS + " FROM assinatura WHERE id = ? FOR UPDATE",
                        AssinaturasJdbc::assinatura,
                        id)
                .stream()
                .findFirst();
    }

    public Optional<Assinatura> ativaDoCliente(long clienteId) {
        return jdbc
                .query(
                        "SELECT "
                                + COLUNAS
                                + " FROM assinatura WHERE cliente_id = ? AND status = 'ATIVA'",
                        AssinaturasJdbc::assinatura,
                        clienteId)
                .stream()
                .findFirst();
    }

    /** A ativa, ou a mais recente. */
    public Optional<Assinatura> doCliente(long clienteId) {
        return jdbc
                .query(
                        "SELECT "
                                + COLUNAS
                                + " FROM assinatura WHERE cliente_id = ?"
                                + " ORDER BY (status = 'ATIVA') DESC, id DESC LIMIT 1",
                        AssinaturasJdbc::assinatura,
                        clienteId)
                .stream()
                .findFirst();
    }

    public List<Assinatura> ativas() {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM assinatura WHERE status = 'ATIVA' ORDER BY id",
                AssinaturasJdbc::assinatura);
    }

    /** Ativas cujo último ciclo já terminou ({@code fim <= hoje}). */
    public List<Long> ativasVencidas(LocalDate hoje) {
        return jdbc.queryForList(
                """
                SELECT a.id FROM assinatura a
                WHERE a.status = 'ATIVA'
                  AND (SELECT max(c.fim) FROM ciclo_assinatura c WHERE c.assinatura_id = a.id) <= ?
                ORDER BY a.id
                """,
                Long.class,
                Date.valueOf(hoje));
    }

    public long criar(long clienteId, long planoId, LocalDate dataBase, long quem, long unidadeId) {
        return jdbc.queryForObject(
                "INSERT INTO assinatura (cliente_id, plano_id, status, data_base, contratada_por,"
                        + " unidade_contratacao_id) VALUES (?, ?, 'ATIVA', ?, ?, ?) RETURNING id",
                Long.class,
                clienteId,
                planoId,
                Date.valueOf(dataBase),
                quem,
                unidadeId);
    }

    /** Assinatura vencida volta a ATIVA com a data base nova (renovação de expirada). */
    public int reativar(long id, String statusEsperado, LocalDate dataBase) {
        return jdbc.update(
                "UPDATE assinatura SET status = 'ATIVA', data_base = ? WHERE id = ? AND status = ?",
                Date.valueOf(dataBase),
                id,
                statusEsperado);
    }

    /** ATIVA → EXPIRADA, ou → CANCELADA quando havia cancelamento agendado. */
    public int encerrar(long id, Instant agora) {
        return jdbc.update(
                """
                UPDATE assinatura SET
                    status = CASE WHEN cancelamento_agendado_em IS NULL THEN 'EXPIRADA' ELSE 'CANCELADA' END,
                    cancelada_em = CASE WHEN cancelamento_agendado_em IS NULL THEN NULL ELSE CAST(? AS timestamptz) END,
                    cancelada_por = cancelamento_agendado_por
                WHERE id = ? AND status = 'ATIVA'
                """,
                Timestamp.from(agora),
                id);
    }

    public int agendarCancelamento(long id, Instant agora, long quem) {
        return jdbc.update(
                "UPDATE assinatura SET cancelamento_agendado_em = ?, cancelamento_agendado_por = ?"
                        + " WHERE id = ? AND status = 'ATIVA' AND cancelamento_agendado_em IS NULL",
                Timestamp.from(agora),
                quem,
                id);
    }

    public int desfazerCancelamento(long id) {
        return jdbc.update(
                "UPDATE assinatura SET cancelamento_agendado_em = NULL, cancelamento_agendado_por = NULL"
                        + " WHERE id = ? AND status = 'ATIVA' AND cancelamento_agendado_em IS NOT NULL",
                id);
    }

    public List<Ciclo> ciclos(long assinaturaId) {
        return jdbc.query(
                "SELECT id, assinatura_id, numero, inicio, fim, preco_pago FROM ciclo_assinatura"
                        + " WHERE assinatura_id = ? ORDER BY numero",
                AssinaturasJdbc::ciclo,
                assinaturaId);
    }

    public long criarCiclo(
            long assinaturaId, int numero, LocalDate inicio, LocalDate fim, BigDecimal preco) {
        return jdbc.queryForObject(
                "INSERT INTO ciclo_assinatura (assinatura_id, numero, inicio, fim, preco_pago)"
                        + " VALUES (?, ?, ?, ?, ?) RETURNING id",
                Long.class,
                assinaturaId,
                numero,
                Date.valueOf(inicio),
                Date.valueOf(fim),
                preco);
    }

    public void criarSaldo(long cicloId, long servicoId, Integer total) {
        jdbc.update(
                "INSERT INTO saldo_ciclo (ciclo_id, servico_id, quantidade_total) VALUES (?, ?, ?)",
                cicloId,
                servicoId,
                total);
    }

    public List<Saldo> saldos(Collection<Long> cicloIds) {
        if (cicloIds.isEmpty()) {
            return List.of();
        }
        return nomeado.query(
                "SELECT id, ciclo_id, servico_id, quantidade_total, quantidade_usada FROM saldo_ciclo"
                        + " WHERE ciclo_id IN (:ids) ORDER BY id",
                new MapSqlParameterSource("ids", cicloIds),
                (l, n) ->
                        new Saldo(
                                l.getLong(1),
                                l.getLong(2),
                                l.getLong(3),
                                l.getObject(4, Integer.class),
                                l.getInt(5)));
    }

    private static Assinatura assinatura(ResultSet l, int n) throws SQLException {
        Object agendadoPor = l.getObject(7);
        return new Assinatura(
                l.getLong(1),
                l.getLong(2),
                l.getLong(3),
                l.getString(4),
                l.getObject(5, LocalDate.class),
                instante(l, 6),
                agendadoPor == null ? null : ((Number) agendadoPor).longValue(),
                instante(l, 8));
    }

    private static Ciclo ciclo(ResultSet l, int n) throws SQLException {
        return new Ciclo(
                l.getLong(1),
                l.getLong(2),
                l.getInt(3),
                l.getObject(4, LocalDate.class),
                l.getObject(5, LocalDate.class),
                l.getBigDecimal(6));
    }

    private static Instant instante(ResultSet l, int coluna) throws SQLException {
        OffsetDateTime valor = l.getObject(coluna, OffsetDateTime.class);
        return valor == null ? null : valor.toInstant();
    }
}
