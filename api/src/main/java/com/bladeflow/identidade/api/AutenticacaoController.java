package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.erro.NaoAutenticadoException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.compartilhado.seguranca.CookiesDeSessao;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.aplicacao.EntrarNaConta;
import com.bladeflow.identidade.aplicacao.RenovarSessao;
import com.bladeflow.identidade.aplicacao.SairDaConta;
import com.bladeflow.identidade.aplicacao.Sessao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login, renovação e logout (P18, ADR-0013, ADR-0015). App recebe os tokens no corpo; painel recebe
 * cookies HttpOnly e o cookie {@code XSRF-TOKEN}.
 */
@RestController
@RequestMapping("/v1/auth")
@Tag(name = "Autenticação")
class AutenticacaoController {

    private final EntrarNaConta entrar;
    private final RenovarSessao renovar;
    private final SairDaConta sair;
    private final CookiesDeSessao cookies;

    AutenticacaoController(
            EntrarNaConta entrar,
            RenovarSessao renovar,
            SairDaConta sair,
            CookiesDeSessao cookies) {
        this.entrar = entrar;
        this.renovar = renovar;
        this.sair = sair;
        this.cookies = cookies;
    }

    @PostMapping("/login")
    @Operation(summary = "Entrar com telefone e senha")
    @ApiResponse(
            responseCode = "200",
            description = "Canal APP: tokens no corpo",
            content = @Content(schema = @Schema(implementation = SessaoAppResponse.class)))
    @ApiResponse(responseCode = "204", description = "Canal PAINEL: sessão em cookies")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "401", description = "CREDENCIAIS_INVALIDAS")
    @ApiResponse(responseCode = "429", description = "LIMITE_TENTATIVAS (cabeçalho Retry-After)")
    ResponseEntity<SessaoAppResponse> login(
            @Valid @RequestBody LoginRequest pedido, HttpServletRequest requisicao) {
        return responder(
                entrar.executar(
                        pedido.telefone(),
                        pedido.senha(),
                        pedido.canal(),
                        requisicao.getRemoteAddr()));
    }

    @PostMapping("/renovacao")
    @Operation(
            summary = "Renovar a sessão",
            description =
                    "App: token de renovação no corpo. Painel: cookie bf_renovacao e cabeçalho"
                            + " X-XSRF-TOKEN.")
    @ApiResponse(
            responseCode = "200",
            description = "Canal APP: tokens novos no corpo",
            content = @Content(schema = @Schema(implementation = SessaoAppResponse.class)))
    @ApiResponse(responseCode = "204", description = "Canal PAINEL: cookies novos")
    @ApiResponse(responseCode = "401", description = "SESSAO_INVALIDA")
    ResponseEntity<SessaoAppResponse> renovacao(
            @RequestBody(required = false) RenovacaoRequest pedido,
            @CookieValue(name = CookiesDeSessao.RENOVACAO, required = false) String cookie) {
        Sessao sessao;
        if (pedido != null
                && pedido.tokenRenovacao() != null
                && !pedido.tokenRenovacao().isBlank()) {
            sessao = renovar.executar(pedido.tokenRenovacao(), Canal.APP);
        } else if (cookie != null && !cookie.isBlank()) {
            sessao = renovar.executar(cookie, Canal.PAINEL);
        } else {
            throw new NaoAutenticadoException(
                    "SESSAO_INVALIDA", "Sua sessão terminou. Entre de novo.");
        }
        return responder(sessao);
    }

    @PostMapping("/logout")
    @Operation(summary = "Sair: encerra a sessão atual")
    @ApiResponse(responseCode = "204", description = "Sessão encerrada (repetir não tem efeito)")
    ResponseEntity<Void> logout(UsuarioAutenticado usuario) {
        sair.executar(usuario.sessaoId());
        ResponseEntity.HeadersBuilder<?> resposta = ResponseEntity.noContent();
        if (usuario.canal() == Canal.PAINEL) {
            resposta.header(HttpHeaders.SET_COOKIE, cookies.apagarAcesso().toString());
            resposta.header(HttpHeaders.SET_COOKIE, cookies.apagarRenovacao().toString());
            resposta.header(HttpHeaders.SET_COOKIE, cookies.apagarCsrf().toString());
        }
        return resposta.build();
    }

    private ResponseEntity<SessaoAppResponse> responder(Sessao sessao) {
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

    record LoginRequest(@NotBlank String telefone, @NotBlank String senha, @NotNull Canal canal) {}

    record RenovacaoRequest(String tokenRenovacao) {}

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
