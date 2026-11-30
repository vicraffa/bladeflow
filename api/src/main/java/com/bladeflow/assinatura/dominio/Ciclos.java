package com.bladeflow.assinatura.dominio;

import java.time.LocalDate;

/**
 * Datas dos ciclos (SPEC 4.4, P06): {@code [inicio, fim)} com {@code fim} exclusivo, calculados
 * sempre a partir da {@code data_base}, nunca do fim do ciclo anterior, para o vencimento não
 * escorregar. Dia que não existe no mês vira o último dia do mês ({@code plusMonths}).
 */
public final class Ciclos {

    public record Intervalo(LocalDate inicio, LocalDate fim) {

        /** Último dia válido ("válido até"). */
        public LocalDate validoAte() {
            return fim.minusDays(1);
        }

        public boolean cobre(LocalDate data) {
            return !data.isBefore(inicio) && data.isBefore(fim);
        }
    }

    private Ciclos() {}

    /**
     * @param k posição do ciclo desde a {@code dataBase} (1 = o que começa nela)
     */
    public static Intervalo intervalo(LocalDate dataBase, int k, int duracaoMeses) {
        if (k < 1 || duracaoMeses < 1) {
            throw new IllegalArgumentException("ciclo e duração começam em 1");
        }
        return new Intervalo(
                dataBase.plusMonths((long) (k - 1) * duracaoMeses),
                dataBase.plusMonths((long) k * duracaoMeses));
    }
}
