package com.bladeflow.compartilhado;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registro de auditoria na mesma transação da alteração (CLAUDE.md, P28). Os snapshots são DTOs com
 * campos de negócio e ids, <b>sem dado pessoal</b> (nada de nome ou telefone).
 */
@Component
public class Auditoria {

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock relogio;

    Auditoria(JdbcTemplate jdbc, JsonMapper json, Clock relogio) {
        this.jdbc = jdbc;
        this.json = json;
        this.relogio = relogio;
    }

    /**
     * @param usuarioId quem fez; nulo só em alteração feita pelo sistema (job, inicialização)
     * @param motivo obrigatório quando a regra exige (ex.: correção de pagamento, P28)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            String entidade,
            long entidadeId,
            String acao,
            Object antes,
            Object depois,
            String motivo,
            Long usuarioId) {
        jdbc.update(
                """
                INSERT INTO auditoria (entidade, entidade_id, acao, antes, depois, motivo, usuario_id, ocorrido_em)
                VALUES (?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?)
                """,
                entidade,
                entidadeId,
                acao,
                antes == null ? null : json.writeValueAsString(antes),
                depois == null ? null : json.writeValueAsString(depois),
                motivo,
                usuarioId,
                Timestamp.from(Instant.now(relogio)));
    }

    /** O {@code depois} do registro mais recente de uma ação, para reler o que foi decidido. */
    @Transactional(readOnly = true)
    public Optional<JsonNode> ultimoDepois(String entidade, long entidadeId, String acao) {
        return jdbc
                .query(
                        """
                        SELECT depois::text FROM auditoria
                        WHERE entidade = ? AND entidade_id = ? AND acao = ?
                        ORDER BY id DESC LIMIT 1
                        """,
                        (linha, n) -> linha.getString(1),
                        entidade,
                        entidadeId,
                        acao)
                .stream()
                .findFirst()
                .map(json::readTree);
    }
}
