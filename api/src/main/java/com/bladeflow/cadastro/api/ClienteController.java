package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.aplicacao.ClientesDaRecepcao;
import com.bladeflow.cadastro.aplicacao.ClientesDaRecepcao.ClienteCadastrado;
import com.bladeflow.cadastro.aplicacao.ClientesDaRecepcao.ClienteVisto;
import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Clientes pela recepção: busca e cadastro rápido (P13). Só ATENDENTE e ADMIN. */
@RestController
@RequestMapping("/v1/clientes")
@Tag(name = "Cadastro")
class ClienteController {

    private final ClientesDaRecepcao clientes;

    ClienteController(ClientesDaRecepcao clientes) {
        this.clientes = clientes;
    }

    @GetMapping
    @Operation(summary = "Buscar clientes por nome ou telefone (a partir de 3 caracteres)")
    @ApiResponse(responseCode = "200", description = "Página de clientes")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (busca curta)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Pagina<ClienteVisto> buscar(
            @RequestParam String busca,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return clientes.buscar(busca, pagina, tamanho);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Cadastro rápido de cliente pela recepção (sem senha)",
            description =
                    "Telefone com conta reaproveita a conta (contaExistente). O cliente acessa o"
                            + " app pela recuperação de senha.")
    @ApiResponse(responseCode = "409", description = "CONTA_DESATIVADA")
    ClienteCadastrado cadastrar(@RequestBody ClienteRequest pedido, UsuarioAutenticado usuario) {
        return clientes.cadastrar(pedido.nome(), pedido.telefone(), usuario.usuarioId());
    }

    record ClienteRequest(String nome, String telefone) {}
}
