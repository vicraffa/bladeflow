package com.bladeflow.compartilhado.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chave do token de acesso (ADR-0015).
 *
 * @param chave Ed25519 em PKCS#8, Base64 ({@code BLADEFLOW_JWT_CHAVE}); obrigatória fora de local e
 *     test
 * @param kid identificador da chave ({@code BLADEFLOW_JWT_KID}), para rotação
 * @param temporaria perfis local e test: gera um par em memória ao subir ({@code
 *     BLADEFLOW_JWT_TEMPORARIA})
 */
@ConfigurationProperties("bladeflow.jwt")
public record PropriedadesJwt(String chave, String kid, boolean temporaria) {}
