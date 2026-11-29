package com.bladeflow.compartilhado.erro;

/**
 * Falha de autenticação em uma regra de negócio (login, renovação): responde 401 (ex.: {@code
 * CREDENCIAIS_INVALIDAS}, {@code SESSAO_INVALIDA}).
 */
public class NaoAutenticadoException extends ErroDeNegocio {

    public NaoAutenticadoException(String codigo, String mensagem) {
        super(codigo, mensagem);
    }
}
