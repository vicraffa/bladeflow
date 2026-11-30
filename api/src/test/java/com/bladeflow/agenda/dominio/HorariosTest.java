package com.bladeflow.agenda.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.agenda.dominio.Horarios.Ocupado;
import com.bladeflow.compartilhado.Fuso;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cálculo dos horários livres, sem banco (SPEC 4.1, P34). */
class HorariosTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 7);
    private static final Instant SEM_MINIMO = Instant.EPOCH;

    @Test
    void intersecaoDoFuncionamentoComAJornada() {
        assertThat(
                        Horarios.intersecao(
                                List.of(faixa("09:00", "19:00")),
                                List.of(faixa("08:00", "12:00"), faixa("13:00", "20:00"))))
                .containsExactly(faixa("09:00", "12:00"), faixa("13:00", "19:00"));
    }

    @Test
    void atendimentoCabeInteiroEOcupadoEncostadoNaoAtrapalha() {
        List<Instant> livres =
                Horarios.livres(
                        DIA,
                        List.of(faixa("09:00", "10:30")),
                        List.of(new Ocupado(em("09:30"), em("10:00"))),
                        30,
                        SEM_MINIMO);

        assertThat(livres).containsExactly(em("09:00"), em("10:00"));
    }

    @Test
    void minimoDeAntecedenciaCortaOsPrimeiros() {
        assertThat(
                        Horarios.livres(
                                DIA, List.of(faixa("09:00", "11:00")), List.of(), 30, em("10:00")))
                .containsExactly(em("10:00"), em("10:15"), em("10:30"));
    }

    @Test
    void faixaForaDaGradeComecaNoProximoQuarto() {
        assertThat(
                        Horarios.livres(
                                DIA, List.of(faixa("09:10", "10:00")), List.of(), 15, SEM_MINIMO))
                .containsExactly(em("09:15"), em("09:30"), em("09:45"));
    }

    @Test
    void atendimentoQueAtravessariaAMeiaNoiteNaoEOferecido() {
        assertThat(
                        Horarios.livres(
                                DIA, List.of(faixa("23:00", "23:45")), List.of(), 60, SEM_MINIMO))
                .isEmpty();
    }

    private static Faixa faixa(String inicio, String fim) {
        return new Faixa(LocalTime.parse(inicio), LocalTime.parse(fim));
    }

    private static Instant em(String hora) {
        return DIA.atTime(LocalTime.parse(hora)).atZone(Fuso.SAO_PAULO).toInstant();
    }
}
