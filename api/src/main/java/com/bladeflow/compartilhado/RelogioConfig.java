package com.bladeflow.compartilhado;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Única fonte de hora da aplicação (ADR-0004). Todo código recebe este {@link Clock}; chamar {@code
 * now()} sem relógio é proibido pelo ArquiteturaTest. Testes substituem por {@code
 * Clock.fixed(...)}.
 */
@Configuration(proxyBeanMethods = false)
public class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
