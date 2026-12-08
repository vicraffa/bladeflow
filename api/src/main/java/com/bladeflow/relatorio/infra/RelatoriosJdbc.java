package com.bladeflow.relatorio.infra;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leitura das visões de caixa, produção e assinaturas (SPEC 3.1, P16; ADR-0028), direto nas
 * tabelas: o {@code relatorio} só lê. Datas civis em São Paulo; o período chega como instantes
 * {@code [inicio, fim)} para usar os índices.
 */
@Repository
public class RelatoriosJdbc {

    private static final String DIA_SP = "(%s AT TIME ZONE 'America/Sao_Paulo')::date";

    public record LinhaDeCaixa(
            LocalDate data,
            long unidadeId,
            String unidade,
            String forma,
            BigDecimal atendimentos,
            BigDecimal assinaturas,
            BigDecimal gorjeta,
            long pagamentos) {}

    public record AtendimentoProduzido(
            long agendamentoId,
            LocalDate data,
            long unidadeId,
            String unidade,
            Long barbeiroId,
            String barbeiro,
            BigDecimal avulsoBruto,
            BigDecimal desconto,
            BigDecimal assinatura,
            BigDecimal gorjeta) {}

    public record ContagemPorPlano(long planoId, long quantidade, BigDecimal valor) {}

    public record Plano(long id, String nome) {}

    public record Vencendo(
            long assinaturaId,
            long clienteId,
            String cliente,
            String plano,
            LocalDate ultimoDia,
            boolean cancelamentoAgendado) {}

    public record UsoDoServico(long servicoId, String servico, long usados, long reservados) {}

    public record TotalDoServico(long servicoId, String servico, long total, boolean ilimitado) {}

    private final NamedParameterJdbcTemplate jdbc;

    RelatoriosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static MapSqlParameterSource periodo(Instant inicio, Instant fim, Long unidadeId) {
        return new MapSqlParameterSource()
                .addValue("inicio", Timestamp.from(inicio))
                .addValue("fim", Timestamp.from(fim))
                .addValue("unidade", unidadeId);
    }

    /** Pagamentos válidos (não anulados) pela data do registro, por dia, unidade e forma. */
    public List<LinhaDeCaixa> caixa(Instant inicio, Instant fim, Long unidadeId) {
        String sql =
                """
                SELECT %1$s AS dia, p.unidade_id, un.nome AS unidade, p.forma,
                       COALESCE(SUM(p.valor) FILTER (WHERE p.agendamento_id IS NOT NULL), 0) AS atendimentos,
                       COALESCE(SUM(p.valor) FILTER (WHERE p.ciclo_assinatura_id IS NOT NULL), 0) AS assinaturas,
                       SUM(p.gorjeta) AS gorjeta,
                       COUNT(*) AS pagamentos
                FROM pagamento p
                JOIN unidade un ON un.id = p.unidade_id
                WHERE p.anulado_em IS NULL
                  AND p.registrado_em >= :inicio AND p.registrado_em < :fim
                  AND (CAST(:unidade AS BIGINT) IS NULL OR p.unidade_id = :unidade)
                GROUP BY dia, p.unidade_id, un.nome, p.forma
                ORDER BY dia, un.nome, p.forma
                """
                        .formatted(DIA_SP.formatted("p.registrado_em"));
        return jdbc.query(
                sql,
                periodo(inicio, fim, unidadeId),
                (rs, i) ->
                        new LinhaDeCaixa(
                                rs.getObject("dia", LocalDate.class),
                                rs.getLong("unidade_id"),
                                rs.getString("unidade"),
                                rs.getString("forma"),
                                rs.getBigDecimal("atendimentos"),
                                rs.getBigDecimal("assinaturas"),
                                rs.getBigDecimal("gorjeta"),
                                rs.getLong("pagamentos")));
    }

    /**
     * Atendimentos concluídos pela data do início: itens avulsos (e cobertos com crédito devolvido)
     * pelo preço gravado, itens cobertos pelo preço gravado do serviço com o barbeiro, e a gorjeta
     * do pagamento válido.
     */
    public List<AtendimentoProduzido> producao(
            Instant inicio, Instant fim, Long unidadeId, Long barbeiroId) {
        String sql =
                """
                SELECT a.id, %1$s AS dia, a.unidade_id, un.nome AS unidade,
                       a.barbeiro_id, ub.nome AS barbeiro, a.desconto,
                       COALESCE(SUM(i.preco_snapshot) FILTER (
                           WHERE i.saldo_ciclo_id IS NULL OR i.credito_devolvido_em IS NOT NULL), 0) AS avulso,
                       COALESCE(SUM(i.preco_snapshot) FILTER (
                           WHERE i.saldo_ciclo_id IS NOT NULL AND i.credito_devolvido_em IS NULL), 0) AS assinatura,
                       COALESCE((SELECT p.gorjeta FROM pagamento p
                                 WHERE p.agendamento_id = a.id AND p.anulado_em IS NULL), 0) AS gorjeta
                FROM agendamento a
                JOIN unidade un ON un.id = a.unidade_id
                JOIN agendamento_item i ON i.agendamento_id = a.id
                LEFT JOIN barbeiro b ON b.id = a.barbeiro_id
                LEFT JOIN usuario ub ON ub.id = b.usuario_id
                WHERE a.status = 'CONCLUIDO'
                  AND a.inicio >= :inicio AND a.inicio < :fim
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_id = :unidade)
                  AND (CAST(:barbeiro AS BIGINT) IS NULL OR a.barbeiro_id = :barbeiro)
                GROUP BY a.id, un.nome, ub.nome
                ORDER BY dia, a.id
                """
                        .formatted(DIA_SP.formatted("a.inicio"));
        return jdbc.query(
                sql,
                periodo(inicio, fim, unidadeId).addValue("barbeiro", barbeiroId),
                (rs, i) ->
                        new AtendimentoProduzido(
                                rs.getLong("id"),
                                rs.getObject("dia", LocalDate.class),
                                rs.getLong("unidade_id"),
                                rs.getString("unidade"),
                                rs.getObject("barbeiro_id", Long.class),
                                rs.getString("barbeiro"),
                                rs.getBigDecimal("avulso"),
                                rs.getBigDecimal("desconto"),
                                rs.getBigDecimal("assinatura"),
                                rs.getBigDecimal("gorjeta")));
    }

    public Optional<Long> barbeiroDoUsuario(long usuarioId) {
        return jdbc
                .query(
                        "SELECT id FROM barbeiro WHERE usuario_id = :usuario",
                        new MapSqlParameterSource("usuario", usuarioId),
                        (rs, i) -> rs.getLong("id"))
                .stream()
                .findFirst();
    }

    public List<Plano> planos() {
        return jdbc.query(
                "SELECT id, nome FROM plano ORDER BY nome, id",
                new MapSqlParameterSource(),
                (rs, i) -> new Plano(rs.getLong("id"), rs.getString("nome")));
    }

    /** Ciclos que começam no período: o primeiro é venda, os seguintes são renovações. */
    public List<ContagemPorPlano> ciclosQueComecam(
            LocalDate de, LocalDate ate, Long unidadeId, boolean primeiro) {
        String sql =
                """
                SELECT a.plano_id, COUNT(*) AS quantidade, SUM(ci.preco_pago) AS valor
                FROM ciclo_assinatura ci
                JOIN assinatura a ON a.id = ci.assinatura_id
                WHERE ci.inicio BETWEEN :de AND :ate
                  AND %s
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_contratacao_id = :unidade)
                GROUP BY a.plano_id
                """
                        .formatted(primeiro ? "ci.numero = 1" : "ci.numero > 1");
        return jdbc.query(
                sql,
                new MapSqlParameterSource()
                        .addValue("de", de)
                        .addValue("ate", ate)
                        .addValue("unidade", unidadeId),
                (rs, i) ->
                        new ContagemPorPlano(
                                rs.getLong("plano_id"),
                                rs.getLong("quantidade"),
                                rs.getBigDecimal("valor")));
    }

    public List<ContagemPorPlano> canceladas(Instant inicio, Instant fim, Long unidadeId) {
        return jdbc.query(
                """
                SELECT a.plano_id, COUNT(*) AS quantidade, 0 AS valor
                FROM assinatura a
                WHERE a.cancelada_em >= :inicio AND a.cancelada_em < :fim
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_contratacao_id = :unidade)
                GROUP BY a.plano_id
                """,
                periodo(inicio, fim, unidadeId),
                (rs, i) ->
                        new ContagemPorPlano(
                                rs.getLong("plano_id"), rs.getLong("quantidade"), BigDecimal.ZERO));
    }

    /** Em vigor no dia pelas datas do ciclo (não depende do job), sem cancelamento até lá. */
    private static final String EM_VIGOR =
            """
            EXISTS (SELECT 1 FROM ciclo_assinatura ci
                    WHERE ci.assinatura_id = a.id AND ci.inicio <= :dia AND ci.fim > :dia)
            AND (a.cancelada_em IS NULL OR a.cancelada_em >= :fimDoDia)
            """;

    public List<ContagemPorPlano> ativas(LocalDate dia, Instant fimDoDia, Long unidadeId) {
        return jdbc.query(
                """
                SELECT a.plano_id, COUNT(*) AS quantidade
                FROM assinatura a
                WHERE %s
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_contratacao_id = :unidade)
                GROUP BY a.plano_id
                """
                        .formatted(EM_VIGOR),
                new MapSqlParameterSource()
                        .addValue("dia", dia)
                        .addValue("fimDoDia", Timestamp.from(fimDoDia))
                        .addValue("unidade", unidadeId),
                (rs, i) ->
                        new ContagemPorPlano(
                                rs.getLong("plano_id"), rs.getLong("quantidade"), BigDecimal.ZERO));
    }

    /** Em vigor hoje e com o último dia pago entre hoje e {@code limite}. */
    public List<Vencendo> vencendo(
            LocalDate hoje, Instant fimDeHoje, LocalDate limite, Long unidadeId) {
        return jdbc.query(
                """
                SELECT a.id, a.cliente_id, u.nome AS cliente, pl.nome AS plano,
                       MAX(ci.fim) - 1 AS ultimo_dia,
                       a.cancelamento_agendado_em IS NOT NULL AS cancelamento_agendado
                FROM assinatura a
                JOIN cliente c ON c.id = a.cliente_id
                JOIN usuario u ON u.id = c.usuario_id
                JOIN plano pl ON pl.id = a.plano_id
                JOIN ciclo_assinatura ci ON ci.assinatura_id = a.id
                WHERE %s
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_contratacao_id = :unidade)
                GROUP BY a.id, u.nome, pl.nome
                HAVING MAX(ci.fim) - 1 BETWEEN :dia AND :limite
                ORDER BY ultimo_dia, u.nome
                """
                        .formatted(EM_VIGOR),
                new MapSqlParameterSource()
                        .addValue("dia", hoje)
                        .addValue("fimDoDia", Timestamp.from(fimDeHoje))
                        .addValue("limite", limite)
                        .addValue("unidade", unidadeId),
                (rs, i) ->
                        new Vencendo(
                                rs.getLong("id"),
                                rs.getLong("cliente_id"),
                                rs.getString("cliente"),
                                rs.getString("plano"),
                                rs.getObject("ultimo_dia", LocalDate.class),
                                rs.getBoolean("cancelamento_agendado")));
    }

    /** Itens cobertos (crédito não devolvido): usados nos concluídos, reservados nos agendados. */
    public List<UsoDoServico> usoDosCreditos(Instant inicio, Instant fim, Long unidadeId) {
        return jdbc.query(
                """
                SELECT s.id, s.nome,
                       COUNT(*) FILTER (WHERE a.status = 'CONCLUIDO') AS usados,
                       COUNT(*) FILTER (WHERE a.status = 'AGENDADO') AS reservados
                FROM agendamento_item i
                JOIN agendamento a ON a.id = i.agendamento_id
                JOIN servico s ON s.id = i.servico_id
                WHERE i.saldo_ciclo_id IS NOT NULL AND i.credito_devolvido_em IS NULL
                  AND a.status IN ('CONCLUIDO', 'AGENDADO')
                  AND a.inicio >= :inicio AND a.inicio < :fim
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_id = :unidade)
                GROUP BY s.id, s.nome
                """,
                periodo(inicio, fim, unidadeId),
                (rs, i) ->
                        new UsoDoServico(
                                rs.getLong("id"),
                                rs.getString("nome"),
                                rs.getLong("usados"),
                                rs.getLong("reservados")));
    }

    /** Créditos dos ciclos em vigor no dia, por serviço; quantidade nula é ilimitado. */
    public List<TotalDoServico> creditosDosCiclos(LocalDate dia, Instant fimDoDia, Long unidadeId) {
        return jdbc.query(
                """
                SELECT s.id, s.nome,
                       COALESCE(SUM(sc.quantidade_total), 0) AS total,
                       BOOL_OR(sc.quantidade_total IS NULL) AS ilimitado
                FROM saldo_ciclo sc
                JOIN ciclo_assinatura ci ON ci.id = sc.ciclo_id
                JOIN assinatura a ON a.id = ci.assinatura_id
                JOIN servico s ON s.id = sc.servico_id
                WHERE ci.inicio <= :dia AND ci.fim > :dia
                  AND (a.cancelada_em IS NULL OR a.cancelada_em >= :fimDoDia)
                  AND (CAST(:unidade AS BIGINT) IS NULL OR a.unidade_contratacao_id = :unidade)
                GROUP BY s.id, s.nome
                """,
                new MapSqlParameterSource()
                        .addValue("dia", dia)
                        .addValue("fimDoDia", Timestamp.from(fimDoDia))
                        .addValue("unidade", unidadeId),
                (rs, i) ->
                        new TotalDoServico(
                                rs.getLong("id"),
                                rs.getString("nome"),
                                rs.getLong("total"),
                                rs.getBoolean("ilimitado")));
    }
}
