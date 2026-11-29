package com.bladeflow.compartilhado.erro;

/** Valor de entrada inválido detectado fora da Bean Validation: responde 400 {@code VALIDACAO}. */
public class EntradaInvalidaException extends ErroDeNegocio {

    private final String campo;

    public EntradaInvalidaException(String campo, String mensagem) {
        super("VALIDACAO", mensagem);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
