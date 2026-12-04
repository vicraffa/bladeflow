package com.bladeflow.pagamento.infra;

import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.pagamento.dominio.Forma;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Acesso à tabela {@code pagamento} (SPEC 4.5). Nada é apagado: a anulação é um {@code UPDATE ...
 * WHERE anulado_em IS NULL} (ADR-0012) e o índice único parcial garante um válido por alvo.
 */
@Repository
public class PagamentosJdbc {

    /** Exatamente um entre {@code agendamentoId} e {@code cicloId} vem preenchido. */
    public record Pagamento(
            long id,
            long unidadeId,
            Long agendamentoId,
            Long cicloId,
            BigDecimal valor,
            BigDecimal gorjeta,
            Forma forma,
            long registradoPor,
            Instant registradoEm,
            Instant anuladoEm,
            Long anuladoPor,
            String motivoAnulacao) {

        public boolean anulado() {
            return anuladoEm != null;
        }
    }

    private static final String COLUNAS =
            "id, unidade_id, agendamento_id, ciclo_assinatura_id, valor, gorjeta, forma,"
                    + " registrado_por, registrado_em, anulado_em, anulado_por, motivo_anulacao";

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    PagamentosJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.nomeado = new NamedParameterJdbcTemplate(jdbc);
    }

    public long inserirDoAgendamento(
            long agendamentoId,
            long unidadeId,
            BigDecimal valor,
            BigDecimal gorjeta,
            Forma forma,
            long quem,
            Instant agora) {
        return jdbc.queryForObject(
                """
                INSERT INTO pagamento (unidade_id, agendamento_id, valor, gorjeta, forma,
                                       registrado_por, registrado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id
                """,
                Long.class,
                unidadeId,
                agendamentoId,
                valor,
                gorjeta,
                forma.name(),
                quem,
                Timestamp.from(agora));
    }

    public Optional<Pagamento> porId(long id) {
        return jdbc
                .query("SELECT " + COLUNAS + " FROM pagamento WHERE id = ?", this::mapear, id)
                .stream()
                .findFirst();
    }

    /** Relê com trava, depois da trava do agendamento (ordem: agendamento → pagamento). */
    public Pagamento travar(long id) {
        return jdbc.queryForObject(
                "SELECT " + COLUNAS + " FROM pagamento WHERE id = ? FOR UPDATE", this::mapear, id);
    }

    public Optional<Pagamento> validoDoAgendamento(long agendamentoId) {
        return jdbc
                .query(
                        "SELECT "
                                + COLUNAS
                                + " FROM pagamento"
                                + " WHERE agendamento_id = ? AND anulado_em IS NULL",
                        this::mapear,
                        agendamentoId)
                .stream()
                .findFirst();
    }

    public List<Pagamento> validosDosAgendamentos(Collection<Long> agendamentoIds) {
        if (agendamentoIds.isEmpty()) {
            return List.of();
        }
        return nomeado.query(
                "SELECT "
                        + COLUNAS
                        + " FROM pagamento"
                        + " WHERE agendamento_id IN (:ids) AND anulado_em IS NULL",
                new MapSqlParameterSource("ids", agendamentoIds),
                this::mapear);
    }

    /** Todos, inclusive os anulados, do mais antigo para o mais novo. */
    public List<Pagamento> doAgendamento(long agendamentoId) {
        return jdbc.query(
                "SELECT " + COLUNAS + " FROM pagamento WHERE agendamento_id = ? ORDER BY id",
                this::mapear,
                agendamentoId);
    }

    public void corrigir(long id, BigDecimal valor, BigDecimal gorjeta, Forma forma) {
        jdbc.update(
                "UPDATE pagamento SET valor = ?, gorjeta = ?, forma = ?"
                        + " WHERE id = ? AND anulado_em IS NULL",
                valor,
                gorjeta,
                forma.name(),
                id);
    }

    /**
     * @return 1 se anulou; 0 se já estava anulado
     */
    public int anular(long id, long quem, Instant agora, String motivo) {
        return jdbc.update(
                "UPDATE pagamento SET anulado_em = ?, anulado_por = ?, motivo_anulacao = ?"
                        + " WHERE id = ? AND anulado_em IS NULL",
                Timestamp.from(agora),
                quem,
                motivo,
                id);
    }

    private Pagamento mapear(ResultSet linha, int n) throws SQLException {
        Timestamp anulado = linha.getTimestamp("anulado_em");
        return new Pagamento(
                linha.getLong("id"),
                linha.getLong("unidade_id"),
                linha.getObject("agendamento_id", Long.class),
                linha.getObject("ciclo_assinatura_id", Long.class),
                Dinheiro.normalizar(linha.getBigDecimal("valor")),
                Dinheiro.normalizar(linha.getBigDecimal("gorjeta")),
                Forma.valueOf(linha.getString("forma")),
                linha.getLong("registrado_por"),
                linha.getTimestamp("registrado_em").toInstant(),
                anulado == null ? null : anulado.toInstant(),
                linha.getObject("anulado_por", Long.class),
                linha.getString("motivo_anulacao"));
    }
}
