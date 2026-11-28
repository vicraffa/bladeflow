package com.bladeflow.compartilhado;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DinheiroTest {

    @Test
    void deveSempreTerDuasCasasDecimais() {
        assertThat(Dinheiro.de("59.9")).isEqualTo(new BigDecimal("59.90"));
        assertThat(Dinheiro.de("40")).isEqualTo(new BigDecimal("40.00"));
    }

    @Test
    void deveArredondarPeloMetodoDoBanqueiro() {
        assertThat(Dinheiro.de("10.005")).isEqualTo(new BigDecimal("10.00"));
        assertThat(Dinheiro.de("10.015")).isEqualTo(new BigDecimal("10.02"));
    }
}
