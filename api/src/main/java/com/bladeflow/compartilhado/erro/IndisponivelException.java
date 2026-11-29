package com.bladeflow.compartilhado.erro;

/** Serviço externo indisponível ou suspenso: responde 503 (ex.: {@code ENVIO_INDISPONIVEL}). */
public class IndisponivelException extends ErroDeNegocio {

    public IndisponivelException(String codigo, String mensagem) {
        super(codigo, mensagem);
    }
}
