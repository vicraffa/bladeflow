package com.bladeflow.compartilhado.erro;

/**
 * Conflito de estado: responde 409 (ex.: {@code HORARIO_INDISPONIVEL}, {@code SALDO_INSUFICIENTE}).
 */
public class ConflitoException extends ErroDeNegocio {

    public ConflitoException(String codigo, String mensagem) {
        super(codigo, mensagem);
    }
}
