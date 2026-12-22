package com.bladeflow.agenda.aplicacao;

import com.bladeflow.compartilhado.Auditoria;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Job do {@code NAO_ATUALIZADO} (SPEC 4.2, P01): o que ainda está {@code AGENDADO} 1 hora depois do
 * fim passa para {@code NAO_ATUALIZADO}, por {@code UPDATE} condicional (ADR-0012), com auditoria
 * em nome do sistema. Nenhuma regra depende do job ter rodado.
 */
@Component
public class MarcarNaoAtualizados {

    private static final Logger log = LoggerFactory.getLogger(MarcarNaoAtualizados.class);
    static final Duration TOLERANCIA = Duration.ofHours(1);

    private final JdbcTemplate jdbc;
    private final Auditoria auditoria;
    private final Clock relogio;

    MarcarNaoAtualizados(JdbcTemplate jdbc, Auditoria auditoria, Clock relogio) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 */5 * * * *", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "agenda-marcar-nao-atualizados", lockAtMostFor = "PT4M")
    @Transactional
    public void agendado() {
        executar();
    }

    /**
     * @return quantos agendamentos mudaram
     */
    @Transactional
    public int executar() {
        Instant limite = Instant.now(relogio).minus(TOLERANCIA);
        List<Long> ids =
                jdbc.queryForList(
                        """
                        UPDATE agendamento SET status = 'NAO_ATUALIZADO'
                        WHERE status = 'AGENDADO' AND fim <= ?
                        RETURNING id
                        """,
                        Long.class,
                        Timestamp.from(limite));
        for (long id : ids) {
            auditoria.registrar(
                    "agendamento",
                    id,
                    MudancasDoAgendamento.STATUS_ALTERADO,
                    Map.of("status", "AGENDADO"),
                    Map.of("status", "NAO_ATUALIZADO"),
                    null,
                    null);
        }
        if (!ids.isEmpty()) {
            log.info("agendamentos marcados como NAO_ATUALIZADO quantidade={}", ids.size());
        }
        return ids.size();
    }
}
