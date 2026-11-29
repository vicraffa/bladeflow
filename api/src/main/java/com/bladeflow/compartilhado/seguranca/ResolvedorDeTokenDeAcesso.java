package com.bladeflow.compartilhado.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Lê o token de acesso do cabeçalho {@code Authorization: Bearer} (app) ou do cookie {@code
 * bf_acesso} (painel). Nas rotas públicas de login e renovação não lê nada: um cookie de acesso
 * vencido não pode impedir de entrar de novo.
 */
class ResolvedorDeTokenDeAcesso implements BearerTokenResolver {

    static final Set<String> ROTAS_PUBLICAS = Set.of("/v1/auth/login", "/v1/auth/renovacao");

    private final DefaultBearerTokenResolver cabecalho = new DefaultBearerTokenResolver();

    @Override
    public String resolve(HttpServletRequest requisicao) {
        if (ROTAS_PUBLICAS.contains(requisicao.getRequestURI())) {
            return null;
        }
        String doCabecalho = cabecalho.resolve(requisicao);
        if (doCabecalho != null) {
            return doCabecalho;
        }
        return CookiesDeSessao.ler(requisicao, CookiesDeSessao.ACESSO).orElse(null);
    }
}
