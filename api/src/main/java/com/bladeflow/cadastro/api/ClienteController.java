package com.bladeflow.cadastro.api;

import com.bladeflow.cadastro.aplicacao.ClientesDaRecepcao;
import com.bladeflow.cadastro.aplicacao.ClientesDaRecepcao.ClienteCadastrado;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Clientes pela recepção: cadastro rápido (P13) e correção da ficha. Só ATENDENTE e ADMIN. A busca
 * e a ficha (leitura) ficam em {@code relatorio} (ADR-0027).
 */
@RestController
@RequestMapping("/v1/clientes")
@Tag(name = "Cadastro")
class ClienteController {

    private final ClientesDaRecepcao clientes;

    ClienteController(ClientesDaRecepcao clientes) {
        this.clientes = clientes;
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

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Corrigir nome e observações do cliente (recepção)",
            description =
                    "Campo ausente fica como está; observações em branco apagam. O telefone não muda"
                            + " por aqui. Não registre dados de saúde nas observações.")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    void editar(@PathVariable long id, @RequestBody EdicaoDeClienteRequest pedido) {
        clientes.editar(id, pedido.nome(), pedido.observacoes());
    }

    record ClienteRequest(String nome, String telefone) {}

    record EdicaoDeClienteRequest(String nome, String observacoes) {}
}
