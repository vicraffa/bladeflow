package com.bladeflow.compartilhado.seguranca;

import com.nimbusds.jose.jwk.OctetKeyPair;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

/**
 * Autenticação da API (ADR-0013, ADR-0015).
 *
 * <ul>
 *   <li>Token de acesso JWT EdDSA, validado como resource server, vindo do cabeçalho Bearer (app)
 *       ou do cookie {@code bf_acesso} (painel), que um filtro põe no cabeçalho depois do CSRF
 *       (ADR-0029).
 *   <li>CSRF só para requisições que mudam estado e se apoiam em cookie (painel); o app, com
 *       Bearer, não usa CSRF.
 *   <li>Sem sessão HTTP; perfis do token viram {@code ROLE_*} para o {@code @PreAuthorize}.
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties({PropriedadesJwt.class, PropriedadesCookies.class})
class SegurancaConfig {

    private static final Set<String> METODOS_SEGUROS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(
            HttpSecurity http,
            JwtDecoder decodificador,
            CookiesDeSessao cookies,
            JsonMapper json,
            @Value("${springdoc.api-docs.enabled:false}") boolean documentacaoPublica)
            throws Exception {
        RespostasDeSeguranca respostas = new RespostasDeSeguranca(json);
        CookieCsrfTokenRepository repositorioCsrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorioCsrf.setCookieCustomizer(
                cookie -> cookie.secure(cookies.seguros()).sameSite("Strict").path("/"));

        http.sessionManagement(
                        sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable())
                .csrf(csrf ->
                        csrf.csrfTokenRepository(repositorioCsrf)
                                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                                .requireCsrfProtectionMatcher(precisaDeCsrf())
                                // Sem sessão HTTP: não troca nem apaga o XSRF-TOKEN a cada
                                // requisição autenticada (ADR-0029).
                                .sessionAuthenticationStrategy(
                                        new NullAuthenticatedSessionStrategy()))
                .addFilterBefore(
                        new CookieDeAcessoComoBearer(), BearerTokenAuthenticationFilter.class)
                .exceptionHandling(erros ->
                        erros.authenticationEntryPoint(respostas).accessDeniedHandler(respostas))
                .oauth2ResourceServer(rs ->
                        rs.bearerTokenResolver(new ResolvedorDeTokenDeAcesso())
                                .authenticationEntryPoint(respostas)
                                .accessDeniedHandler(respostas)
                                .jwt(jwt ->
                                        jwt.decoder(decodificador)
                                                .jwtAuthenticationConverter(conversorDePerfis())))
                .authorizeHttpRequests(regras -> {
                    regras.requestMatchers("/actuator/health", "/actuator/health/**").permitAll();
                    regras.requestMatchers(
                                    ResolvedorDeTokenDeAcesso.ROTAS_PUBLICAS.toArray(String[]::new))
                            .permitAll();
                    if (documentacaoPublica) {
                        regras.requestMatchers(
                                        "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                                .permitAll();
                    }
                    regras.anyRequest().authenticated();
                });
        return http.build();
    }

    /** Muda estado, chegou com cookie de sessão e sem Bearer; login e afins ficam de fora. */
    private static RequestMatcher precisaDeCsrf() {
        return requisicao ->
                !METODOS_SEGUROS.contains(requisicao.getMethod())
                        && requisicao.getHeader(HttpHeaders.AUTHORIZATION) == null
                        && !ResolvedorDeTokenDeAcesso.ROTAS_SEM_CSRF.contains(
                                requisicao.getRequestURI())
                        && temCookieDeSessao(requisicao);
    }

    private static boolean temCookieDeSessao(HttpServletRequest requisicao) {
        return CookiesDeSessao.ler(requisicao, CookiesDeSessao.ACESSO).isPresent()
                || CookiesDeSessao.ler(requisicao, CookiesDeSessao.RENOVACAO).isPresent();
    }

    private static JwtAuthenticationConverter conversorDePerfis() {
        JwtGrantedAuthoritiesConverter perfis = new JwtGrantedAuthoritiesConverter();
        perfis.setAuthoritiesClaimName(EmissorDeToken.CLAIM_PERFIS);
        perfis.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(perfis);
        return conversor;
    }

    /**
     * Valida assinatura EdDSA, emissor e validade. A validade usa o {@link Clock} da aplicação
     * (ADR-0004), nunca o relógio do sistema.
     */
    @Bean
    JwtDecoder decodificadorJwt(OctetKeyPair chaveJwt, Clock relogio) {
        JwtTimestampValidator validade = new JwtTimestampValidator(Duration.ZERO);
        validade.setClock(relogio);
        List<OAuth2TokenValidator<Jwt>> validadores =
                List.of(validade, new JwtIssuerValidator(EmissorDeToken.EMISSOR));
        return new DecodificadorJwt(chaveJwt, new DelegatingOAuth2TokenValidator<>(validadores));
    }

    /** Sem usuários em memória: a autenticação é só por token (evita a senha gerada do Boot). */
    @Bean
    UserDetailsService semUsuariosEmMemoria() {
        return new InMemoryUserDetailsManager();
    }
}
