package com.bladeflow.compartilhado.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cookies do painel (ADR-0015).
 *
 * @param seguros atributo Secure; desligado só no perfil local, que roda em http ({@code
 *     BLADEFLOW_COOKIES_SEGUROS})
 */
@ConfigurationProperties("bladeflow.cookies")
public record PropriedadesCookies(boolean seguros) {}
