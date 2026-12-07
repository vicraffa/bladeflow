package com.bladeflow.relatorio.api;

import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.relatorio.aplicacao.ClientesDaRecepcaoVistos;
import com.bladeflow.relatorio.aplicacao.ClientesDaRecepcaoVistos.ClienteDaRecepcao;
import com.bladeflow.relatorio.aplicacao.ClientesDaRecepcaoVistos.FichaDoCliente;
import com.bladeflow.relatorio.aplicacao.ClientesDaRecepcaoVistos.FiltroDeAssinatura;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Lista e ficha de clientes da recepção (ADR-0027). A edição fica no {@code cadastro}. */
@RestController
@Tag(name = "Cadastro")
class ClientesVistosController {

    private final ClientesDaRecepcaoVistos clientes;

    ClientesVistosController(ClientesDaRecepcaoVistos clientes) {
        this.clientes = clientes;
    }

    @GetMapping("/v1/clientes")
    @Operation(
            summary = "Clientes da recepção: busca por nome ou telefone e filtro de assinatura",
            description =
                    "Busca vazia lista todos; com texto, a partir de 3 caracteres. Cada cliente traz"
                            + " o acesso ao app, a assinatura (a ativa ou a mais recente), o último"
                            + " atendimento concluído e o próximo agendamento.")
    @ApiResponse(responseCode = "200", description = "Página de clientes")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (busca curta)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Pagina<ClienteDaRecepcao> buscar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) FiltroDeAssinatura assinatura,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return clientes.buscar(busca, assinatura, pagina, tamanho);
    }

    @GetMapping("/v1/clientes/{id}")
    @Operation(summary = "Ficha do cliente (recepção): dados, observações e resumo")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    FichaDoCliente ficha(@PathVariable long id) {
        return clientes.ficha(id);
    }
}
