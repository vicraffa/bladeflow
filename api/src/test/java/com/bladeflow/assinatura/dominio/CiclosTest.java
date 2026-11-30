package com.bladeflow.assinatura.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bladeflow.assinatura.dominio.Ciclos.Intervalo;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Datas dos ciclos a partir da data base (SPEC 4.4, P06). */
class CiclosTest {

    @Test
    void contratadoEm31DeJaneiroNaoEscorrega() {
        LocalDate base = LocalDate.of(2027, 1, 31);

        assertThat(Ciclos.intervalo(base, 1, 1))
                .isEqualTo(new Intervalo(base, LocalDate.of(2027, 2, 28)));
        assertThat(Ciclos.intervalo(base, 2, 1))
                .isEqualTo(new Intervalo(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)));
        assertThat(Ciclos.intervalo(base, 3, 1))
                .isEqualTo(new Intervalo(LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30)));
    }

    @Test
    void fimExclusivoEValidoAteNoDiaAnterior() {
        Intervalo ciclo = Ciclos.intervalo(LocalDate.of(2026, 12, 4), 1, 3);

        assertThat(ciclo.fim()).isEqualTo(LocalDate.of(2027, 3, 4));
        assertThat(ciclo.validoAte()).isEqualTo(LocalDate.of(2027, 3, 3));
        assertThat(ciclo.cobre(LocalDate.of(2027, 3, 3))).isTrue();
        assertThat(ciclo.cobre(LocalDate.of(2027, 3, 4))).isFalse();
        assertThat(ciclo.cobre(LocalDate.of(2026, 12, 4))).isTrue();
    }

    @Test
    void cicloEDuracaoComecamEmUm() {
        assertThatThrownBy(() -> Ciclos.intervalo(LocalDate.of(2026, 1, 1), 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
