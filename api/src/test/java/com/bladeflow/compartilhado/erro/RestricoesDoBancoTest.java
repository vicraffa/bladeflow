package com.bladeflow.compartilhado.erro;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Tradução da restrição violada numa corrida para o código 409 (docs/padroes/api.md). */
class RestricoesDoBancoTest {

    @Test
    void deveAcharARestricaoNaCadeiaDeCausas() {
        var erro =
                new DataIntegrityViolationException(
                        "could not execute statement",
                        new SQLException(
                                "ERROR: conflicting key value violates exclusion constraint"
                                        + " \"ex_jornada_barbeiro_intervalo\"",
                                "23P01"));

        assertThat(RestricoesDoBanco.traduzir(erro))
                .get()
                .extracting(RestricoesDoBanco.Traducao::codigo)
                .isEqualTo("HORARIOS_SOBREPOSTOS");
    }

    /** Regressão (revisão do PR #7): conta criada ao mesmo tempo para o mesmo telefone. */
    @Test
    void telefoneUnicoViraConflitoENao500() {
        var erro =
                new DataIntegrityViolationException(
                        "x",
                        new SQLException(
                                "duplicate key value violates unique constraint"
                                        + " \"uk_usuario_telefone\"",
                                "23505"));

        assertThat(RestricoesDoBanco.traduzir(erro))
                .get()
                .extracting(RestricoesDoBanco.Traducao::codigo)
                .isEqualTo("TELEFONE_EM_USO");
    }

    @Test
    void restricaoDesconhecidaNaoETraduzida() {
        var erro =
                new DataIntegrityViolationException(
                        "x", new SQLException("violates \"uk_qualquer_outra\"", "23505"));

        assertThat(RestricoesDoBanco.traduzir(erro)).isEmpty();
    }
}
