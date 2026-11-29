package com.bladeflow.compartilhado.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Respostas do filtro de segurança no mesmo formato da API (Problem Details com {@code codigo}):
 * 401 {@code NAO_AUTENTICADO} e 403 {@code SEM_PERMISSAO}.
 */
class RespostasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper json;

    RespostasDeSeguranca(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void commence(
            HttpServletRequest requisicao,
            HttpServletResponse resposta,
            AuthenticationException erro)
            throws IOException {
        escrever(
                requisicao,
                resposta,
                HttpStatus.UNAUTHORIZED,
                "NAO_AUTENTICADO",
                "Entre na sua conta para continuar.");
    }

    @Override
    public void handle(
            HttpServletRequest requisicao, HttpServletResponse resposta, AccessDeniedException erro)
            throws IOException {
        escrever(
                requisicao,
                resposta,
                HttpStatus.FORBIDDEN,
                "SEM_PERMISSAO",
                "Você não tem permissão para esta ação.");
    }

    private void escrever(
            HttpServletRequest requisicao,
            HttpServletResponse resposta,
            HttpStatus status,
            String codigo,
            String detalhe)
            throws IOException {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("type", "about:blank");
        corpo.put("title", status.getReasonPhrase());
        corpo.put("status", status.value());
        corpo.put("detail", detalhe);
        corpo.put("instance", requisicao.getRequestURI());
        corpo.put("codigo", codigo);
        resposta.setStatus(status.value());
        resposta.setContentType("application/problem+json");
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(resposta.getOutputStream(), corpo);
    }
}
