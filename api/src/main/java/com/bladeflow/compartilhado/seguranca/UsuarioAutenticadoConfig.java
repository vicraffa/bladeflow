package com.bladeflow.compartilhado.seguranca;

import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Permite declarar {@link UsuarioAutenticado} como parâmetro de um método de controller. */
@Configuration(proxyBeanMethods = false)
class UsuarioAutenticadoConfig implements WebMvcConfigurer {

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvedores) {
        resolvedores.add(new Resolvedor());
    }

    private static final class Resolvedor implements HandlerMethodArgumentResolver {

        @Override
        public boolean supportsParameter(MethodParameter parametro) {
            return parametro.getParameterType().equals(UsuarioAutenticado.class);
        }

        @Override
        public Object resolveArgument(
                MethodParameter parametro,
                ModelAndViewContainer modelo,
                NativeWebRequest requisicao,
                WebDataBinderFactory binders) {
            Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
            if (autenticacao != null && autenticacao.getPrincipal() instanceof Jwt jwt) {
                return UsuarioAutenticado.de(jwt);
            }
            throw new IllegalStateException("rota sem autenticação pedindo UsuarioAutenticado");
        }
    }
}
