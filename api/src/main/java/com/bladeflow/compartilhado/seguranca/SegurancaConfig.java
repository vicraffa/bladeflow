package com.bladeflow.compartilhado.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Segurança provisória do scaffold: ainda não há login. Libera só o health (e a documentação da API
 * quando habilitada, no perfil local) e responde 401 para todo o resto.
 *
 * <p>A autenticação de verdade (JWT de acesso + token de renovação, cookies e CSRF no painel) entra
 * no PR de identidade, conforme ADR-0013.
 */
@Configuration(proxyBeanMethods = false)
class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(
            HttpSecurity http,
            @Value("${springdoc.api-docs.enabled:false}") boolean documentacaoPublica)
            throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(
                        sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .exceptionHandling(erros ->
                        erros.authenticationEntryPoint(
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(regras -> {
                    regras.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    if (documentacaoPublica) {
                        regras.requestMatchers(
                                        "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                                .permitAll();
                    }
                    regras.anyRequest().authenticated();
                });
        return http.build();
    }

    /** Sem usuários até o login existir; evita o usuário com senha gerada do Spring Boot. */
    @Bean
    UserDetailsService semUsuarios() {
        return new InMemoryUserDetailsManager();
    }
}
