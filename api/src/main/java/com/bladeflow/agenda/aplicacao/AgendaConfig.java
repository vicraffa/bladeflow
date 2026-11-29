package com.bladeflow.agenda.aplicacao;

import java.security.SecureRandom;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Sorteio do "qualquer um" (P04); os testes podem trocar por um gerador com semente. */
@Configuration(proxyBeanMethods = false)
class AgendaConfig {

    @Bean
    RandomGenerator sorteioDaAgenda() {
        return new SecureRandom();
    }
}
