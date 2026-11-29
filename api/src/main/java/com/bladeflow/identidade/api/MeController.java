package com.bladeflow.identidade.api;

import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.aplicacao.ConsultarMinhaConta;
import com.bladeflow.identidade.aplicacao.ConsultarMinhaConta.MinhaConta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dados da conta de quem está autenticado. Só usa o id do token (CLAUDE.md). */
@RestController
@Tag(name = "Minha conta")
class MeController {

    private final ConsultarMinhaConta consultar;

    MeController(ConsultarMinhaConta consultar) {
        this.consultar = consultar;
    }

    @GetMapping("/v1/me")
    @Operation(summary = "Minha conta: nome e perfis")
    @ApiResponse(responseCode = "200", description = "Conta de quem está autenticado")
    @ApiResponse(responseCode = "401", description = "NAO_AUTENTICADO ou SESSAO_INVALIDA")
    MeResponse me(UsuarioAutenticado usuario) {
        return MeResponse.de(consultar.executar(usuario.usuarioId()));
    }

    record MeResponse(long id, String nome, List<String> perfis) {

        static MeResponse de(MinhaConta conta) {
            return new MeResponse(
                    conta.id(),
                    conta.nome(),
                    conta.perfis().stream().map(Enum::name).sorted().toList());
        }
    }
}
