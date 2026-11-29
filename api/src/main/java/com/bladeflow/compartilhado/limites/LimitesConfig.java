package com.bladeflow.compartilhado.limites;

import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.jdbc.PrimaryKeyMapper;
import io.github.bucket4j.distributed.proxy.ExpiredEntriesCleaner;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.postgresql.Bucket4jPostgreSQL;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.sql.DataSource;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Bucket4j sobre a tabela {@code bucket4j} (V3), com o relógio da aplicação (ADR-0004). */
@Configuration(proxyBeanMethods = false)
class LimitesConfig {

    @Bean
    ProxyManager<String> baldesDeLimite(DataSource dataSource, Clock relogio) {
        return Bucket4jPostgreSQL.selectForUpdateBasedBuilder(dataSource)
                .primaryKeyMapper(PrimaryKeyMapper.STRING)
                .table("bucket4j")
                .idColumn("id")
                .stateColumn("state")
                .expiresAtColumn("expires_at")
                .expirationAfterWrite(
                        ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(
                                Duration.ofMinutes(1)))
                .clientClock(new RelogioDoLimite(relogio))
                .build();
    }

    /** Converte o {@link Clock} injetado para o relógio do Bucket4j. */
    private record RelogioDoLimite(Clock relogio) implements TimeMeter {

        @Override
        public long currentTimeNanos() {
            Instant agora = relogio.instant();
            return agora.getEpochSecond() * 1_000_000_000L + agora.getNano();
        }

        @Override
        public boolean isWallClockBased() {
            return true;
        }
    }

    /** Apaga contadores vencidos; recupera sozinho se uma execução falhar. */
    @Component
    static class LimparLimitesVencidos {

        private static final Logger log = LoggerFactory.getLogger(LimparLimitesVencidos.class);
        private static final int LOTE = 1000;

        private final ProxyManager<String> baldes;

        LimparLimitesVencidos(ProxyManager<String> baldes) {
            this.baldes = baldes;
        }

        @Scheduled(cron = "0 10 * * * *", zone = "America/Sao_Paulo")
        @SchedulerLock(name = "limites-limpar-vencidos", lockAtMostFor = "PT10M")
        public void executar() {
            if (!(baldes instanceof ExpiredEntriesCleaner limpador)) {
                return;
            }
            int total = 0;
            int apagados;
            do {
                apagados = limpador.removeExpired(LOTE);
                total += apagados;
            } while (apagados == LOTE);
            log.info("contadores de limite vencidos apagados quantidade={}", total);
        }
    }
}
