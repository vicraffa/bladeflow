package com.bladeflow.identidade.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import org.junit.jupiter.api.Test;

class TelefoneTest {

    @Test
    void deveNormalizarComOuSemMascara() {
        assertThat(Telefone.normalizar("(11) 98765-4321")).isEqualTo("+5511987654321");
        assertThat(Telefone.normalizar("11987654321")).isEqualTo("+5511987654321");
        assertThat(Telefone.normalizar("+55 11 98765-4321")).isEqualTo("+5511987654321");
        assertThat(Telefone.normalizar("011987654321")).isEqualTo("+5511987654321");
        assertThat(Telefone.normalizar("(11) 3456-7890")).isEqualTo("+551134567890");
    }

    @Test
    void deveRecusarForaDoBrasilOuIncompleto() {
        for (String invalido :
                new String[] {"+14155550100", "98765-4321", "", "abc", "+55 (00) 98765-4321"}) {
            assertThatThrownBy(() -> Telefone.normalizar(invalido))
                    .as(invalido)
                    .isInstanceOf(EntradaInvalidaException.class);
        }
    }
}
