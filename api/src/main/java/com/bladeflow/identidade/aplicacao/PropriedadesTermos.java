package com.bladeflow.identidade.aplicacao;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Versão atual dos termos de uso e da política de privacidade (LGPD, SPEC 7, P32). Variável {@code
 * BLADEFLOW_TERMOS_VERSAO}; o cadastro só aceita esta versão.
 */
@ConfigurationProperties("bladeflow.termos")
public record PropriedadesTermos(String versao) {

    public PropriedadesTermos {
        if (versao == null || versao.isBlank()) {
            throw new IllegalStateException("BLADEFLOW_TERMOS_VERSAO não definida");
        }
        versao = versao.strip();
    }
}
