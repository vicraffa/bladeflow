package com.bladeflow.cadastro.dominio;

import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import java.time.Instant;
import java.time.LocalTime;

/** Grade de horários de 15 minutos (SPEC 4.1), em hora de parede de São Paulo. */
public final class Grade {

    public static final int MINUTOS = 15;

    private Grade() {}

    public static boolean naGrade(LocalTime hora) {
        return hora.getMinute() % MINUTOS == 0 && hora.getSecond() == 0 && hora.getNano() == 0;
    }

    public static void exigir(String campo, LocalTime hora) {
        if (hora == null) {
            throw new EntradaInvalidaException(campo, "Informe o horário.");
        }
        if (!naGrade(hora)) {
            throw new EntradaInvalidaException(
                    campo, "Use horários de 15 em 15 minutos (ex.: 09:00, 09:15).");
        }
    }

    public static void exigir(String campo, Instant instante) {
        exigir(campo, instante.atZone(Fuso.SAO_PAULO).toLocalTime());
    }
}
