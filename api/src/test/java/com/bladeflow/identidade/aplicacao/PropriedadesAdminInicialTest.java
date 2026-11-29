package com.bladeflow.identidade.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PropriedadesAdminInicialTest {

    @Test
    void deveAceitarAsTresVariaveisPreenchidas() {
        var propriedades = new PropriedadesAdminInicial("Ana", "11988887777", "senha-boa");
        assertThat(propriedades.nenhumaDefinida()).isFalse();
        assertThat(propriedades.problemas()).isEmpty();
    }

    @Test
    void deveIgnorarQuandoNenhumaFoiDefinida() {
        assertThat(new PropriedadesAdminInicial(null, " ", null).nenhumaDefinida()).isTrue();
    }

    @Test
    void deveApontarVariaveisFaltandoESenhaCurta() {
        assertThat(new PropriedadesAdminInicial("Ana", null, "curta").problemas())
                .containsExactly(
                        "BLADEFLOW_ADMIN_INICIAL_TELEFONE não definida",
                        "BLADEFLOW_ADMIN_INICIAL_SENHA precisa de pelo menos 8 caracteres");
    }
}
