package com.bladeflow.relatorio.infra;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leitura dos clientes para a recepção (ADR-0027): conta, vínculo, observações e o resumo dos
 * atendimentos, direto nas tabelas (o {@code relatorio} só lê). A situação da assinatura vem do
 * {@code assinatura}; aqui só o filtro, pelas mesmas datas de ciclo.
 */
@Repository
public class ClientesVistosJdbc {

    public record Linha(
            long clienteId,
            long usuarioId,
            String nome,
            String telefone,
            boolean acessoAoApp,
            String observacoes,
            Instant ultimoAtendimento,
            Instant proximoAgendamento) {}

    private final NamedParameterJdbcTemplate jdbc;

    ClientesVistosJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Assinatura ATIVA com ciclo ainda em vigor ou futuro (o status do job pode estar atrasado).
     */
    private static final String EM_VIGOR =
            """
            EXISTS (SELECT 1 FROM assinatura a
                    JOIN ciclo_assinatura ci ON ci.assinatura_id = a.id
                    WHERE a.cliente_id = c.id AND a.status = 'ATIVA' AND ci.fim > :hoje)
            """;

    private static final String ALGUMA =
            "EXISTS (SELECT 1 FROM assinatura a WHERE a.cliente_id = c.id)";

    private static final String DE =
            """
            FROM usuario u
            JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = 'CLIENTE'
            JOIN cliente c ON c.usuario_id = u.id
            WHERE u.anonimizado_em IS NULL
            """;

    private static final String FILTRO =
            """
            AND (:texto = ''
                 OR lower(unaccent(u.nome)) LIKE '%' || lower(unaccent(:texto)) || '%' ESCAPE '\\'
                 OR (:digitos <> '' AND u.telefone LIKE '%' || :digitos || '%'))
            AND (:assinatura = ''
                 OR (:assinatura = 'COM' AND %1$s)
                 OR (:assinatura = 'EXPIRADA' AND NOT %1$s AND %2$s)
                 OR (:assinatura = 'SEM' AND NOT %2$s))
            """
                    .replace("%1$s", EM_VIGOR.strip())
                    .replace("%2$s", ALGUMA);

    private static final String COLUNAS =
            """
            SELECT c.id, u.id, u.nome, u.telefone, u.senha_hash IS NOT NULL, c.observacoes,
                   (SELECT max(ag.inicio) FROM agendamento ag
                    WHERE ag.cliente_id = c.id AND ag.status = 'CONCLUIDO'),
                   (SELECT min(ag.inicio) FROM agendamento ag
                    WHERE ag.cliente_id = c.id AND ag.status = 'AGENDADO' AND ag.inicio >= :agora)
            """;

    public List<Linha> buscar(
            String texto,
            String digitos,
            String assinatura,
            LocalDate hoje,
            Instant agora,
            int pagina,
            int tamanho) {
        return jdbc.query(
                COLUNAS + DE + FILTRO + " ORDER BY u.nome, u.id LIMIT :limite OFFSET :deslocamento",
                parametros(texto, digitos, assinatura, hoje, agora)
                        .addValue("limite", tamanho)
                        .addValue("deslocamento", (long) pagina * tamanho),
                (linha, n) -> linha(linha));
    }

    public long contar(
            String texto, String digitos, String assinatura, LocalDate hoje, Instant agora) {
        Long total =
                jdbc.queryForObject(
                        "SELECT count(*) " + DE + FILTRO,
                        parametros(texto, digitos, assinatura, hoje, agora),
                        Long.class);
        return total == null ? 0 : total;
    }

    public Optional<Linha> ficha(long clienteId, Instant agora) {
        return jdbc
                .query(
                        COLUNAS + DE + " AND c.id = :cliente",
                        new MapSqlParameterSource()
                                .addValue("cliente", clienteId)
                                .addValue("agora", Timestamp.from(agora)),
                        (linha, n) -> linha(linha))
                .stream()
                .findFirst();
    }

    private static Linha linha(java.sql.ResultSet r) throws java.sql.SQLException {
        Timestamp ultimo = r.getTimestamp(7);
        Timestamp proximo = r.getTimestamp(8);
        return new Linha(
                r.getLong(1),
                r.getLong(2),
                r.getString(3),
                r.getString(4),
                r.getBoolean(5),
                r.getString(6),
                ultimo == null ? null : ultimo.toInstant(),
                proximo == null ? null : proximo.toInstant());
    }

    private static MapSqlParameterSource parametros(
            String texto, String digitos, String assinatura, LocalDate hoje, Instant agora) {
        return new MapSqlParameterSource()
                .addValue("texto", texto)
                .addValue("digitos", digitos)
                .addValue("assinatura", assinatura)
                .addValue("hoje", hoje)
                .addValue("agora", Timestamp.from(agora));
    }
}
