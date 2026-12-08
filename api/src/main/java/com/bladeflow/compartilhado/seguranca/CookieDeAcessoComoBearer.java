package com.bladeflow.compartilhado.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Entrega o token do cookie {@code bf_acesso} (painel) ao resource server como {@code
 * Authorization: Bearer}, depois do filtro de CSRF (ADR-0029).
 *
 * <p>O resource server do Spring Security dispensa o CSRF de toda requisição em que o {@code
 * BearerTokenResolver} acha um token. Se o resolvedor lesse o cookie, o painel ficaria sem CSRF.
 * Por isso o resolvedor lê só o cabeçalho, e este filtro, que roda depois do {@code CsrfFilter},
 * põe o cookie no cabeçalho. Nas rotas públicas não faz nada: um cookie vencido não pode impedir de
 * entrar de novo.
 */
class CookieDeAcessoComoBearer extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Optional<String> token =
                requisicao.getHeader(HttpHeaders.AUTHORIZATION) == null
                                && !ResolvedorDeTokenDeAcesso.ROTAS_PUBLICAS.contains(
                                        requisicao.getRequestURI())
                        ? CookiesDeSessao.ler(requisicao, CookiesDeSessao.ACESSO)
                        : Optional.empty();
        cadeia.doFilter(
                token.<HttpServletRequest>map(t -> new ComBearer(requisicao, t)).orElse(requisicao),
                resposta);
    }

    private static final class ComBearer extends HttpServletRequestWrapper {

        private final String valor;

        ComBearer(HttpServletRequest requisicao, String token) {
            super(requisicao);
            this.valor = "Bearer " + token;
        }

        @Override
        public String getHeader(String nome) {
            return HttpHeaders.AUTHORIZATION.equalsIgnoreCase(nome) ? valor : super.getHeader(nome);
        }

        @Override
        public Enumeration<String> getHeaders(String nome) {
            return HttpHeaders.AUTHORIZATION.equalsIgnoreCase(nome)
                    ? Collections.enumeration(Set.of(valor))
                    : super.getHeaders(nome);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> nomes = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
            nomes.add(HttpHeaders.AUTHORIZATION);
            return Collections.enumeration(nomes);
        }
    }
}
