package com.bladeflow.compartilhado;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Valores em dinheiro: {@link BigDecimal} com escala 2 e arredondamento {@code HALF_EVEN}. Nunca
 * {@code new BigDecimal(double)}; comparar com {@code compareTo}, não {@code equals}.
 */
public final class Dinheiro {

    public static final int ESCALA = 2;
    public static final RoundingMode ARREDONDAMENTO = RoundingMode.HALF_EVEN;

    private Dinheiro() {}

    /** Cria um valor a partir do texto (ex.: {@code "59.90"}), como chega no JSON. */
    public static BigDecimal de(String valor) {
        return normalizar(new BigDecimal(valor));
    }

    public static BigDecimal normalizar(BigDecimal valor) {
        return valor.setScale(ESCALA, ARREDONDAMENTO);
    }
}
