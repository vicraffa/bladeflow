package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.api.RespostaDeSessao.SessaoAppResponse;
import com.bladeflow.identidade.aplicacao.CadastrarCliente;
import com.bladeflow.identidade.aplicacao.ConfirmarCadastro;
import com.bladeflow.identidade.aplicacao.PedirRecuperacao;
import com.bladeflow.identidade.aplicacao.RedefinirSenha;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cadastro pelo app e recuperação de senha por código SMS (SPEC 3.2, P19, P32, ADR-0017). Os
 * pedidos de código respondem sempre igual: nunca revelam se o número tem conta.
 */
@RestController
@RequestMapping("/v1/auth")
@Tag(name = "Autenticação")
class CadastroController {

    static final String ENVIO_CADASTRO =
            "Se o número puder ser cadastrado, enviamos um código por SMS.";
    static final String ENVIO_RECUPERACAO = "Se o número estiver cadastrado, enviamos um código.";

    private final CadastrarCliente cadastrar;
    private final ConfirmarCadastro confirmar;
    private final PedirRecuperacao pedirRecuperacao;
    private final RedefinirSenha redefinir;
    private final RespostaDeSessao resposta;

    CadastroController(
            CadastrarCliente cadastrar,
            ConfirmarCadastro confirmar,
            PedirRecuperacao pedirRecuperacao,
            RedefinirSenha redefinir,
            RespostaDeSessao resposta) {
        this.cadastrar = cadastrar;
        this.confirmar = confirmar;
        this.pedirRecuperacao = pedirRecuperacao;
        this.redefinir = redefinir;
        this.resposta = resposta;
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Criar conta pelo app: envia o código por SMS")
    @ApiResponse(responseCode = "202", description = "Resposta sempre igual, exista ou não a conta")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "422", description = "TERMOS_DESATUALIZADOS")
    @ApiResponse(responseCode = "429", description = "LIMITE_ENVIO (cabeçalho Retry-After)")
    @ApiResponse(responseCode = "503", description = "ENVIO_INDISPONIVEL")
    EnvioResponse cadastro(
            @Valid @RequestBody CadastroRequest pedido, HttpServletRequest requisicao) {
        cadastrar.executar(
                pedido.nome(),
                pedido.telefone(),
                pedido.senha(),
                pedido.versaoTermos(),
                requisicao.getRemoteAddr());
        return new EnvioResponse(ENVIO_CADASTRO);
    }

    @PostMapping("/cadastro/confirmacao")
    @Operation(summary = "Confirmar o cadastro com o código: abre a sessão do app")
    @ApiResponse(
            responseCode = "200",
            description = "Tokens do app no corpo",
            content = @Content(schema = @Schema(implementation = SessaoAppResponse.class)))
    @ApiResponse(responseCode = "422", description = "CODIGO_INVALIDO")
    @ApiResponse(responseCode = "429", description = "LIMITE_TENTATIVAS (cabeçalho Retry-After)")
    SessaoAppResponse confirmacaoDoCadastro(
            @Valid @RequestBody ConfirmacaoRequest pedido, HttpServletRequest requisicao) {
        return SessaoAppResponse.de(
                confirmar.executar(pedido.telefone(), pedido.codigo(), requisicao.getRemoteAddr()));
    }

    @PostMapping("/recuperacao")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Esqueci minha senha: envia o código por SMS")
    @ApiResponse(responseCode = "202", description = "Resposta sempre igual, exista ou não a conta")
    @ApiResponse(responseCode = "429", description = "LIMITE_ENVIO (cabeçalho Retry-After)")
    @ApiResponse(responseCode = "503", description = "ENVIO_INDISPONIVEL")
    EnvioResponse recuperacao(
            @Valid @RequestBody RecuperacaoRequest pedido, HttpServletRequest requisicao) {
        pedirRecuperacao.executar(pedido.telefone(), requisicao.getRemoteAddr());
        return new EnvioResponse(ENVIO_RECUPERACAO);
    }

    @PostMapping("/recuperacao/confirmacao")
    @Operation(summary = "Definir senha nova com o código: encerra as outras sessões e entra")
    @ApiResponse(
            responseCode = "200",
            description = "Canal APP: tokens no corpo",
            content = @Content(schema = @Schema(implementation = SessaoAppResponse.class)))
    @ApiResponse(responseCode = "204", description = "Canal PAINEL: sessão em cookies")
    @ApiResponse(responseCode = "422", description = "CODIGO_INVALIDO")
    @ApiResponse(responseCode = "429", description = "LIMITE_TENTATIVAS (cabeçalho Retry-After)")
    ResponseEntity<SessaoAppResponse> confirmacaoDaRecuperacao(
            @Valid @RequestBody RedefinicaoRequest pedido, HttpServletRequest requisicao) {
        return resposta.responder(
                redefinir.executar(
                        pedido.telefone(),
                        pedido.codigo(),
                        pedido.novaSenha(),
                        pedido.canal(),
                        requisicao.getRemoteAddr()));
    }

    record CadastroRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank String telefone,
            @NotBlank @Size(min = 8, max = 128) String senha,
            @NotBlank String versaoTermos) {}

    record ConfirmacaoRequest(
            @NotBlank String telefone, @NotBlank @Pattern(regexp = "\\d{6}") String codigo) {}

    record RecuperacaoRequest(@NotBlank String telefone) {}

    record RedefinicaoRequest(
            @NotBlank String telefone,
            @NotBlank @Pattern(regexp = "\\d{6}") String codigo,
            @NotBlank @Size(min = 8, max = 128) String novaSenha,
            @NotNull Canal canal) {}

    record EnvioResponse(String mensagem) {}
}
