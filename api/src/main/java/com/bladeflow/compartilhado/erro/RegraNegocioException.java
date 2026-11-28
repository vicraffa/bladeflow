package com.bladeflow.compartilhado.erro;

/** Regra de negócio violada: responde 422 (ex.: {@code ANTECEDENCIA_INSUFICIENTE}). */
public class RegraNegocioException extends ErroDeNegocio {

    public RegraNegocioException(String codigo, String mensagem) {
        super(codigo, mensagem);
    }
}
