package com.bladeflow.compartilhado.erro;

/**
 * Recurso inexistente ou que não pode ser visto por quem pediu: responde 404 {@code
 * NAO_ENCONTRADO}.
 */
public class NaoEncontradoException extends ErroDeNegocio {

    public NaoEncontradoException(String mensagem) {
        super("NAO_ENCONTRADO", mensagem);
    }
}
