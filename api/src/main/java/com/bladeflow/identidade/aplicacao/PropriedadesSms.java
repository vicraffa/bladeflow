package com.bladeflow.identidade.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SMS de verificação (P19, P32, ADR-0017). Variáveis {@code BLADEFLOW_SMS_CANAL}, {@code
 * BLADEFLOW_SMS_SEGREDO}, {@code BLADEFLOW_SMS_TEMPORARIO} e {@code BLADEFLOW_SMS_TETO}.
 *
 * @param canal {@code desligado} (padrão: envio recusado com 503) ou {@code falso} (só local/test:
 *     a mensagem vai para o log)
 * @param segredo chave do HMAC dos códigos, com pelo menos 32 caracteres; obrigatória fora de
 *     local/test
 * @param temporario {@code true} em local/test: segredo gerado em memória ao subir
 * @param teto SMS por dia no fuso de São Paulo; atingido, os envios param e o ADMIN é avisado
 */
@ConfigurationProperties("bladeflow.sms")
public record PropriedadesSms(Canal canal, String segredo, boolean temporario, Integer teto) {

    static final int SEGREDO_MINIMO = 32;
    static final int TETO_PADRAO = 300;

    public enum Canal {
        DESLIGADO,
        FALSO
    }

    public PropriedadesSms {
        canal = canal == null ? Canal.DESLIGADO : canal;
        teto = teto == null ? TETO_PADRAO : teto;
    }
}
