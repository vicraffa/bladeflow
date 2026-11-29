package com.bladeflow.cadastro.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Semana de funcionamento ou jornada: grade de 15 min e intervalos sem sobreposição (P30). */
class IntervaloTest {

    @Test
    void intervalosEncostadosNoMesmoDiaSaoAceitosEOrdenados() {
        List<Intervalo> semana =
                Intervalo.validarSemana(
                        List.of(
                                new Intervalo(1, hora("13:00"), hora("18:00")),
                                new Intervalo(1, hora("09:00"), hora("13:00")),
                                new Intervalo(3, hora("09:00"), hora("12:00"))));

        assertThat(semana)
                .extracting(Intervalo::inicio)
                .containsExactly(hora("09:00"), hora("13:00"), hora("09:00"));
    }

    @Test
    void sobreposicaoParcialNoMesmoDiaERecusadaMasEmDiasDiferentesNao() {
        assertThatThrownBy(() ->
                        Intervalo.validarSemana(
                                List.of(
                                        new Intervalo(2, hora("09:00"), hora("12:00")),
                                        new Intervalo(2, hora("11:45"), hora("14:00")))))
                .isInstanceOf(RegraNegocioException.class)
                .hasFieldOrPropertyWithValue("codigo", "HORARIOS_SOBREPOSTOS");

        assertThat(
                        Intervalo.validarSemana(
                                List.of(
                                        new Intervalo(2, hora("09:00"), hora("12:00")),
                                        new Intervalo(3, hora("11:45"), hora("14:00")))))
                .hasSize(2);
    }

    @Test
    void foraDaGradeDiaInvalidoOuFimAntesDoInicioSaoEntradaInvalida() {
        for (Intervalo invalido :
                List.of(
                        new Intervalo(1, hora("09:05"), hora("12:00")),
                        new Intervalo(0, hora("09:00"), hora("12:00")),
                        new Intervalo(1, hora("12:00"), hora("12:00")),
                        new Intervalo(1, null, hora("12:00")))) {
            assertThatThrownBy(() -> Intervalo.validarSemana(List.of(invalido)))
                    .as(invalido.toString())
                    .isInstanceOf(EntradaInvalidaException.class);
        }
    }

    private static LocalTime hora(String texto) {
        return LocalTime.parse(texto);
    }
}
