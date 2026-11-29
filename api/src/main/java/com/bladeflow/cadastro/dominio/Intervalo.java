package com.bladeflow.cadastro.dominio;

import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/**
 * Intervalo semanal em hora de parede de São Paulo: funcionamento da unidade ou jornada do barbeiro
 * (SPEC 3.1, P30). Dia ISO, 1 = segunda.
 */
public record Intervalo(int diaSemana, LocalTime inicio, LocalTime fim) {

    /**
     * Confere a semana inteira: dia de 1 a 7, horários na grade de 15 min, fim depois do início
     * (400) e nenhum intervalo sobreposto no mesmo dia (422 {@code HORARIOS_SOBREPOSTOS}).
     */
    public static List<Intervalo> validarSemana(List<Intervalo> semana) {
        for (Intervalo intervalo : semana) {
            if (intervalo.diaSemana < 1 || intervalo.diaSemana > 7) {
                throw new EntradaInvalidaException("diaSemana", "O dia vai de 1 (segunda) a 7.");
            }
            Grade.exigir("inicio", intervalo.inicio);
            Grade.exigir("fim", intervalo.fim);
            if (!intervalo.fim.isAfter(intervalo.inicio)) {
                throw new EntradaInvalidaException("fim", "O fim precisa ser depois do início.");
            }
        }
        List<Intervalo> ordenada =
                semana.stream()
                        .sorted(
                                Comparator.comparingInt(Intervalo::diaSemana)
                                        .thenComparing(Intervalo::inicio))
                        .toList();
        for (int i = 1; i < ordenada.size(); i++) {
            Intervalo anterior = ordenada.get(i - 1);
            Intervalo atual = ordenada.get(i);
            if (anterior.diaSemana == atual.diaSemana && atual.inicio.isBefore(anterior.fim)) {
                throw new RegraNegocioException(
                        "HORARIOS_SOBREPOSTOS", "Há intervalos sobrepostos no mesmo dia.");
            }
        }
        return ordenada;
    }
}
