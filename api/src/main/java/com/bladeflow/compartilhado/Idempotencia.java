package com.bladeflow.compartilhado;

import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code Idempotency-Key} dos POST que criam recurso (ADR-0012, ADR-0021). Na mesma transação do
 * caso de uso: {@link #travarEProcurar} trava a chave e diz se ela já criou um recurso; depois de
 * criar, {@link #registrar} grava a chave. Guarda só o {@code recurso_id}, nunca o corpo.
 */
@Component
public class Idempotencia {

    private static final Logger log = LoggerFactory.getLogger(Idempotencia.class);
    static final Duration VALIDADE = Duration.ofHours(24);

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final Clock relogio;

    Idempotencia(JdbcTemplate jdbc, JsonMapper json, Clock relogio) {
        this.jdbc = jdbc;
        this.json = json;
        this.relogio = relogio;
    }

    /** SHA-256 do corpo canônico (um record com os campos que definem o pedido). */
    public String hash(Object corpoCanonico) {
        try {
            byte[] resumo =
                    MessageDigest.getInstance("SHA-256")
                            .digest(
                                    json.writeValueAsString(corpoCanonico)
                                            .getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível", erro);
        }
    }

    /**
     * Trava a chave do usuário até o fim da transação e devolve o recurso que ela já criou. A mesma
     * chave com outro corpo (ou outra operação) é recusada com {@code
     * CHAVE_IDEMPOTENCIA_REUTILIZADA}. Chave vencida é apagada e vale como nova.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Long> travarEProcurar(
            long usuarioId, UUID chave, String operacao, String hashCorpo) {
        jdbc.query(
                "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                (ResultSetExtractor<Void>) resultado -> null,
                "idempotencia:" + usuarioId + ":" + chave);
        List<Registro> encontrados =
                jdbc.query(
                        "SELECT operacao, hash_corpo, recurso_id, expira_em FROM chave_idempotencia"
                                + " WHERE usuario_id = ? AND chave = ?",
                        (linha, n) ->
                                new Registro(
                                        linha.getString(1),
                                        linha.getString(2),
                                        linha.getLong(3),
                                        linha.getTimestamp(4).toInstant()),
                        usuarioId,
                        chave);
        if (encontrados.isEmpty()) {
            return Optional.empty();
        }
        Registro registro = encontrados.getFirst();
        if (!registro.expiraEm().isAfter(Instant.now(relogio))) {
            jdbc.update(
                    "DELETE FROM chave_idempotencia WHERE usuario_id = ? AND chave = ?",
                    usuarioId,
                    chave);
            return Optional.empty();
        }
        if (!registro.operacao().equals(operacao) || !registro.hashCorpo().equals(hashCorpo)) {
            throw new RegraNegocioException(
                    "CHAVE_IDEMPOTENCIA_REUTILIZADA",
                    "Esta chave de envio já foi usada para outro pedido.");
        }
        return Optional.of(registro.recursoId());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            long usuarioId, UUID chave, String operacao, String hashCorpo, long recursoId) {
        Instant agora = Instant.now(relogio);
        jdbc.update(
                """
                INSERT INTO chave_idempotencia
                    (usuario_id, chave, operacao, hash_corpo, recurso_id, criado_em, expira_em)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                usuarioId,
                chave,
                operacao,
                hashCorpo,
                recursoId,
                Timestamp.from(agora),
                Timestamp.from(agora.plus(VALIDADE)));
    }

    /** Apaga as chaves vencidas uma vez por dia; recupera sozinho se um dia falhar. */
    @Scheduled(cron = "0 40 4 * * *", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "compartilhado-limpar-chaves-idempotencia", lockAtMostFor = "PT10M")
    @Transactional
    public void limparVencidas() {
        int apagadas =
                jdbc.update(
                        "DELETE FROM chave_idempotencia WHERE expira_em <= ?",
                        Timestamp.from(Instant.now(relogio)));
        log.info("chaves de idempotência vencidas apagadas quantidade={}", apagadas);
    }

    private record Registro(String operacao, String hashCorpo, long recursoId, Instant expiraEm) {}
}
