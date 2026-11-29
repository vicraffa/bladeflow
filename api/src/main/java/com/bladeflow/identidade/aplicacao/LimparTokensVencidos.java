package com.bladeflow.identidade.aplicacao;

import com.bladeflow.identidade.infra.TokenRenovacaoRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Apaga tokens de renovação vencidos ou revogados há mais de 7 dias. Recupera sozinho o que ficou
 * para trás se um dia não rodar (ARQUITETURA, Jobs).
 */
@Component
class LimparTokensVencidos {

    private static final Logger log = LoggerFactory.getLogger(LimparTokensVencidos.class);
    private static final Duration RETENCAO = Duration.ofDays(7);

    private final TokenRenovacaoRepository tokens;
    private final Clock relogio;

    LimparTokensVencidos(TokenRenovacaoRepository tokens, Clock relogio) {
        this.tokens = tokens;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 30 4 * * *", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "identidade-limpar-tokens-vencidos", lockAtMostFor = "PT10M")
    @Transactional
    public void executar() {
        int apagados = tokens.apagarVencidos(Instant.now(relogio).minus(RETENCAO));
        log.info("tokens de renovação vencidos apagados quantidade={}", apagados);
    }
}
