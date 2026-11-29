package com.bladeflow.identidade.aplicacao;

import com.bladeflow.identidade.infra.CadastroJdbc;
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
 * Cadastro pelo app sem o código confirmado expira em 1 hora (SPEC 5): o telefone fica livre. Roda
 * a cada 15 min e recupera sozinho o que ficou para trás.
 */
@Component
class ExpirarCadastrosPendentes {

    private static final Logger log = LoggerFactory.getLogger(ExpirarCadastrosPendentes.class);
    static final Duration VALIDADE = Duration.ofHours(1);

    private final CadastroJdbc cadastro;
    private final Clock relogio;

    ExpirarCadastrosPendentes(CadastroJdbc cadastro, Clock relogio) {
        this.cadastro = cadastro;
        this.relogio = relogio;
    }

    @Scheduled(cron = "0 */15 * * * *", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "identidade-expirar-cadastros-pendentes", lockAtMostFor = "PT10M")
    @Transactional
    public void executar() {
        int apagados = cadastro.apagarCadastrosPendentes(Instant.now(relogio).minus(VALIDADE));
        log.info("cadastros não confirmados apagados quantidade={}", apagados);
    }
}
