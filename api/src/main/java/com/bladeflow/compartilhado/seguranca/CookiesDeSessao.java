package com.bladeflow.compartilhado.seguranca;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Cookies da sessão do painel (ADR-0015): HttpOnly, SameSite=Strict e Secure (exceto no perfil
 * local). O token de renovação só trafega nas rotas de autenticação.
 */
@Component
public class CookiesDeSessao {

    public static final String ACESSO = "bf_acesso";
    public static final String RENOVACAO = "bf_renovacao";
    public static final String CSRF = "XSRF-TOKEN";
    static final String CAMINHO_ACESSO = "/v1";
    static final String CAMINHO_RENOVACAO = "/v1/auth";

    private final boolean seguros;

    CookiesDeSessao(PropriedadesCookies propriedades) {
        this.seguros = propriedades.seguros();
    }

    public ResponseCookie acesso(String token, Duration validade) {
        return cookie(ACESSO, token, CAMINHO_ACESSO, validade);
    }

    public ResponseCookie renovacao(String token, Duration validade) {
        return cookie(RENOVACAO, token, CAMINHO_RENOVACAO, validade);
    }

    public ResponseCookie apagarAcesso() {
        return cookie(ACESSO, "", CAMINHO_ACESSO, Duration.ZERO);
    }

    public ResponseCookie apagarRenovacao() {
        return cookie(RENOVACAO, "", CAMINHO_RENOVACAO, Duration.ZERO);
    }

    /**
     * Token CSRF do painel: valor aleatório, legível pelo JavaScript (sem HttpOnly), que o painel
     * devolve no cabeçalho {@code X-XSRF-TOKEN}. A conferência é do Spring Security, que compara
     * cookie e cabeçalho. Gravado aqui, como cabeçalho, junto dos outros cookies da sessão.
     */
    public ResponseCookie csrf(Duration validade) {
        return ResponseCookie.from(CSRF, UUID.randomUUID().toString())
                .httpOnly(false)
                .secure(seguros)
                .sameSite("Strict")
                .path("/")
                .maxAge(validade)
                .build();
    }

    public ResponseCookie apagarCsrf() {
        return ResponseCookie.from(CSRF, "")
                .httpOnly(false)
                .secure(seguros)
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }

    boolean seguros() {
        return seguros;
    }

    static Optional<String> ler(HttpServletRequest requisicao, String nome) {
        Cookie[] cookies = requisicao.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> cookie.getName().equals(nome))
                .map(Cookie::getValue)
                .filter(valor -> !valor.isBlank())
                .findFirst();
    }

    private ResponseCookie cookie(String nome, String valor, String caminho, Duration validade) {
        return ResponseCookie.from(nome, valor)
                .httpOnly(true)
                .secure(seguros)
                .sameSite("Strict")
                .path(caminho)
                .maxAge(validade)
                .build();
    }
}
