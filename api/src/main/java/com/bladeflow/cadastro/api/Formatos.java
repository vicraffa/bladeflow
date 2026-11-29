package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.dominio.Intervalo;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Conversões da API do cadastro: horas {@code HH:mm}, instantes com o deslocamento de SP. */
final class Formatos {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private Formatos() {}

    record IntervaloJson(Integer diaSemana, LocalTime inicio, LocalTime fim) {}

    record IntervaloResposta(int diaSemana, String inicio, String fim) {

        static IntervaloResposta de(Intervalo intervalo) {
            return new IntervaloResposta(
                    intervalo.diaSemana(), hora(intervalo.inicio()), hora(intervalo.fim()));
        }
    }

    static String hora(LocalTime hora) {
        return hora == null ? null : HORA.format(hora);
    }

    static OffsetDateTime instante(Instant instante) {
        return instante.atZone(Fuso.SAO_PAULO).toOffsetDateTime();
    }

    static List<Intervalo> intervalos(List<IntervaloJson> semana) {
        if (semana == null) {
            throw new EntradaInvalidaException("intervalos", "Envie a lista de intervalos.");
        }
        return semana.stream()
                .map(intervalo -> {
                    if (intervalo == null || intervalo.diaSemana() == null) {
                        throw new EntradaInvalidaException("diaSemana", "Informe o dia da semana.");
                    }
                    return new Intervalo(
                            intervalo.diaSemana(), intervalo.inicio(), intervalo.fim());
                })
                .toList();
    }

    static List<IntervaloResposta> respostas(List<Intervalo> semana) {
        return semana.stream().map(IntervaloResposta::de).toList();
    }
}
