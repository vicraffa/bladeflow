package com.bladeflow.agenda.dominio;

import com.bladeflow.compartilhado.Fuso;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Cálculo dos horários livres de um barbeiro num dia (SPEC 4.1, P34), sem banco: janela =
 * funcionamento ∩ jornada; o atendimento inteiro cabe num único intervalo da janela, não toca
 * bloqueio nem outro agendamento ativo e começa a partir do mínimo (antecedência).
 */
public final class Horarios {

    public static final int GRADE_MINUTOS = 15;

    /** Intervalo de hora de parede de São Paulo, {@code [inicio, fim)}. */
    public record Faixa(LocalTime inicio, LocalTime fim) {}

    /** Intervalo de instantes, {@code [inicio, fim)}. */
    public record Ocupado(Instant inicio, Instant fim) {

        boolean tocaEm(Instant de, Instant ate) {
            return inicio.isBefore(ate) && fim.isAfter(de);
        }
    }

    private Horarios() {}

    /** Interseção de duas listas de faixas do mesmo dia. */
    public static List<Faixa> intersecao(List<Faixa> a, List<Faixa> b) {
        List<Faixa> resultado = new ArrayList<>();
        for (Faixa x : a) {
            for (Faixa y : b) {
                LocalTime inicio = x.inicio().isAfter(y.inicio()) ? x.inicio() : y.inicio();
                LocalTime fim = x.fim().isBefore(y.fim()) ? x.fim() : y.fim();
                if (inicio.isBefore(fim)) {
                    resultado.add(new Faixa(inicio, fim));
                }
            }
        }
        resultado.sort(Comparator.comparing(Faixa::inicio));
        return resultado;
    }

    /** Inícios livres na grade de 15 min, em ordem. */
    public static List<Instant> livres(
            LocalDate data,
            List<Faixa> janela,
            List<Ocupado> ocupados,
            int duracaoMinutos,
            Instant minimo) {
        List<Instant> livres = new ArrayList<>();
        // Em minutos do dia: o LocalTime dá a volta na meia-noite (23:00 + 60 min = 00:00) e
        // deixava passar atendimento além do fim da faixa (regressão em HorariosTest).
        for (Faixa faixa : janela) {
            int fimDaFaixa = minutos(faixa.fim());
            int primeiro = minutos(faixa.inicio());
            int resto = primeiro % GRADE_MINUTOS;
            boolean exato =
                    resto == 0 && faixa.inicio().getSecond() == 0 && faixa.inicio().getNano() == 0;
            int comeco = exato ? primeiro : primeiro - resto + GRADE_MINUTOS;
            for (int m = comeco; m + duracaoMinutos <= fimDaFaixa; m += GRADE_MINUTOS) {
                Instant inicio =
                        data.atTime(LocalTime.ofSecondOfDay(m * 60L))
                                .atZone(Fuso.SAO_PAULO)
                                .toInstant();
                Instant fim = inicio.plusSeconds(duracaoMinutos * 60L);
                if (!inicio.isBefore(minimo)
                        && ocupados.stream().noneMatch(o -> o.tocaEm(inicio, fim))) {
                    livres.add(inicio);
                }
            }
        }
        return livres;
    }

    private static int minutos(LocalTime hora) {
        return hora.toSecondOfDay() / 60;
    }

    /** Confere um início específico (a criação confere de novo, depois das travas). */
    public static boolean livre(
            Instant inicio,
            LocalDate data,
            List<Faixa> janela,
            List<Ocupado> ocupados,
            int duracaoMinutos,
            Instant minimo) {
        return livres(data, janela, ocupados, duracaoMinutos, minimo).contains(inicio);
    }

    /** O atendimento {@code [inicio, fim)} cabe inteiro numa das faixas do dia? */
    public static boolean cabe(Instant inicio, Instant fim, LocalDate data, List<Faixa> faixas) {
        return faixas.stream()
                .anyMatch(f -> {
                    Instant de = data.atTime(f.inicio()).atZone(Fuso.SAO_PAULO).toInstant();
                    Instant ate = data.atTime(f.fim()).atZone(Fuso.SAO_PAULO).toInstant();
                    return !inicio.isBefore(de) && !fim.isAfter(ate);
                });
    }

    /** Algum dos ocupados toca {@code [de, ate)}? */
    public static boolean toca(List<Ocupado> ocupados, Instant de, Instant ate) {
        return ocupados.stream().anyMatch(o -> o.tocaEm(de, ate));
    }

    public static boolean naGrade(Instant instante) {
        LocalTime hora = instante.atZone(Fuso.SAO_PAULO).toLocalTime();
        return hora.getMinute() % GRADE_MINUTOS == 0
                && hora.getSecond() == 0
                && hora.getNano() == 0;
    }
}
