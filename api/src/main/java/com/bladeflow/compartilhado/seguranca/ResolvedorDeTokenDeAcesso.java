package com.bladeflow.compartilhado.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Lê o token de acesso do cabeçalho {@code Authorization: Bearer} (app) ou do cookie {@code
 * bf_acesso} (painel). Nas rotas públicas (login, renovação, cadastro...) não lê nada: um cookie de
 * acesso vencido não pode impedir de entrar de novo.
 */
class ResolvedorDeTokenDeAcesso implements BearerTokenResolver {

    /** Rotas abertas: não exigem nem leem o token de acesso. */
    static final Set<String> ROTAS_PUBLICAS =
            Set.of(
                    "/v1/auth/login",
                    "/v1/auth/renovacao",
                    "/v1/auth/cadastro",
                    "/v1/auth/cadastro/confirmacao",
                    "/v1/auth/recuperacao",
                    "/v1/auth/recuperacao/confirmacao",
                    "/v1/config/termos");

    /**
     * Rotas que abrem sessão ou pedem código sem estar logado: ficam fora do CSRF (protegidas pelo
     * {@code SameSite=Strict}), para um cookie antigo no navegador não impedir de entrar.
     */
    static final Set<String> ROTAS_SEM_CSRF =
            Set.of(
                    "/v1/auth/login",
                    "/v1/auth/cadastro",
                    "/v1/auth/cadastro/confirmacao",
                    "/v1/auth/recuperacao",
                    "/v1/auth/recuperacao/confirmacao");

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
