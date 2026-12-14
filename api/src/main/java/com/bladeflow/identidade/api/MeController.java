package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.aplicacao.ConsultarMinhaConta;
import com.bladeflow.identidade.aplicacao.ConsultarMinhaConta.MinhaConta;
import com.bladeflow.identidade.aplicacao.TrocarSenha;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Dados da conta de quem está autenticado. Só usa o id do token (CLAUDE.md). */
@RestController
@Tag(name = "Minha conta")
class MeController {

    private final ConsultarMinhaConta consultar;
    private final TrocarSenha trocarSenha;

    MeController(ConsultarMinhaConta consultar, TrocarSenha trocarSenha) {
        this.consultar = consultar;
        this.trocarSenha = trocarSenha;
    }

    @GetMapping("/v1/me")
    @Operation(summary = "Minha conta: nome, telefone e perfis")
    @ApiResponse(responseCode = "200", description = "Conta de quem está autenticado")
    @ApiResponse(responseCode = "401", description = "NAO_AUTENTICADO ou SESSAO_INVALIDA")
    MeResponse me(UsuarioAutenticado usuario) {
        return MeResponse.de(consultar.executar(usuario.usuarioId()));
    }

    @PutMapping("/v1/me/senha")
    @Operation(
            summary = "Trocar a senha: a sessão atual continua e as outras são encerradas (P40)",
            description =
                    "Repetir o pedido depois de uma troca certa é recusado com"
                            + " SENHA_ATUAL_INCORRETA, sem efeito.")
    @ApiResponse(responseCode = "204", description = "Senha trocada")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "401", description = "NAO_AUTENTICADO ou SESSAO_INVALIDA")
    @ApiResponse(responseCode = "422", description = "SENHA_ATUAL_INCORRETA")
    @ApiResponse(
            responseCode = "429",
            description = "LIMITE_TENTATIVAS: 5 senhas atuais erradas em 15 min (Retry-After)")
    ResponseEntity<Void> senha(
            @Valid @RequestBody TrocaDeSenhaRequest pedido, UsuarioAutenticado usuario) {
        trocarSenha.executar(usuario, pedido.senhaAtual(), pedido.novaSenha());
        return ResponseEntity.noContent().build();
    }

    record TrocaDeSenhaRequest(
            @NotBlank @Size(max = 128) String senhaAtual,
            @NotBlank @Size(min = 8, max = 128) String novaSenha) {}

    record MeResponse(long id, String nome, String telefone, List<String> perfis) {

        static MeResponse de(MinhaConta conta) {
            return new MeResponse(
                    conta.id(),
                    conta.nome(),
                    conta.telefone(),
                    conta.perfis().stream().map(Enum::name).sorted().toList());
        }
    }
}
