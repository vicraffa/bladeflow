package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.seguranca.Canal;
import java.time.Duration;
import java.time.Instant;

/**
 * Par de tokens emitido no login e em cada renovação.
 *
 * @param renovacaoValidade quanto falta para o token de renovação vencer (Max-Age do cookie)
 */
public record Sessao(
        Canal canal,
        String tokenAcesso,
        Instant acessoExpiraEm,
        Duration acessoValidade,
        String tokenRenovacao,
        Instant renovacaoExpiraEm,
        Duration renovacaoValidade) {}
