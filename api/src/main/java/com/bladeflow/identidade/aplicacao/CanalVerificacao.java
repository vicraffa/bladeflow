package com.bladeflow.identidade.aplicacao;

/**
 * Por onde sai o código de verificação (P20). Hoje: canal falso (local/test) ou desligado; o
 * provedor de SMS real entra num PR próprio (P32).
 */
public interface CanalVerificacao {

    /** {@code false} quando não há como enviar: o pedido é recusado antes de gastar limites. */
    boolean disponivel();

    /** Envia a mensagem; o texto nunca leva nome nem outro dado pessoal. */
    void enviar(String telefone, String mensagem);
}
