package com.bladeflow;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Relógio que o teste controla (docs/padroes/testes.md: relógio fixo em todo teste com tempo).
 * Começa sempre em {@link #INICIO}; cada teste chama {@link #reiniciar()} e avança quando precisa.
 */
public class RelogioDeTeste extends Clock {

    /** Sexta, 4 de dezembro de 2026, 10:00 em São Paulo. */
    public static final Instant INICIO = Instant.parse("2026-12-04T13:00:00Z");

    private volatile Instant agora = INICIO;

    public void reiniciar() {
        agora = INICIO;
    }

    public void avancar(Duration quanto) {
        agora = agora.plus(quanto);
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return this;
    }

    /** Substitui o {@code Clock} da aplicação nos testes de integração. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }
    }
}
