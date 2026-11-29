package com.bladeflow.identidade.aplicacao;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Senhas em Argon2id (SPEC 7, ADR-0013). */
@Configuration(proxyBeanMethods = false)
class SenhaConfig {

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
