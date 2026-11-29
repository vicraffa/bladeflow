package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.CookiesDeSessao;
import com.bladeflow.identidade.aplicacao.Sessao;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Resposta de quem abre uma sessão (login, confirmação de cadastro, redefinição de senha): o APP
 * recebe os tokens no corpo; o PAINEL recebe 204 e os cookies (ADR-0015).
 */
@Component
class RespostaDeSessao {

    private final CookiesDeSessao cookies;

    RespostaDeSessao(CookiesDeSessao cookies) {
        this.cookies = cookies;
    }

    ResponseEntity<SessaoAppResponse> responder(Sessao sessao) {
        if (sessao.canal() == Canal.APP) {
            return ResponseEntity.ok(SessaoAppResponse.de(sessao));
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.csrf(sessao.renovacaoValidade()).toString())
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookies.acesso(sessao.tokenAcesso(), sessao.acessoValidade()).toString())
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookies.renovacao(sessao.tokenRenovacao(), sessao.renovacaoValidade())
                                .toString())
                .build();
    }

    record SessaoAppResponse(
            String tokenAcesso,
            Instant acessoExpiraEm,
            String tokenRenovacao,
            Instant renovacaoExpiraEm) {

        static SessaoAppResponse de(Sessao sessao) {
            return new SessaoAppResponse(
                    sessao.tokenAcesso(),
                    sessao.acessoExpiraEm(),
                    sessao.tokenRenovacao(),
                    sessao.renovacaoExpiraEm());
        }
    }
}
