package com.bladeflow.assinatura.api;

import com.bladeflow.assinatura.aplicacao.ConsultasDePlanos;
import com.bladeflow.assinatura.aplicacao.ConsultasDePlanos.PlanoVisto;
import com.bladeflow.assinatura.aplicacao.GestaoDePlanos;
import com.bladeflow.assinatura.aplicacao.GestaoDePlanos.ItemInformado;
import com.bladeflow.assinatura.aplicacao.GestaoDePlanos.PlanoInformado;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Planos de assinatura (SPEC 4.4). Escrita só ADMIN; leitura para autenticados. */
@RestController
@Tag(name = "Assinatura")
class PlanoController {

    private final GestaoDePlanos gestao;
    private final ConsultasDePlanos consultas;

    PlanoController(GestaoDePlanos gestao, ConsultasDePlanos consultas) {
        this.gestao = gestao;
        this.consultas = consultas;
    }

    @GetMapping("/v1/planos")
    @Operation(summary = "Planos (inativos só para o ADMIN, com incluirInativos)")
    List<PlanoResposta> listar(
            @RequestParam(defaultValue = "false") boolean incluirInativos,
            UsuarioAutenticado usuario) {
        return consultas.listar(incluirInativos && usuario.tem(Perfil.ADMIN)).stream()
                .map(PlanoResposta::de)
                .toList();
    }

    @GetMapping("/v1/planos/{id}")
    @Operation(summary = "Plano com os serviços")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    PlanoResposta detalhe(@PathVariable long id, UsuarioAutenticado usuario) {
        return PlanoResposta.de(consultas.detalhe(id, usuario.tem(Perfil.ADMIN)));
    }

    @PostMapping("/v1/planos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Criar plano (ADMIN)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "422", description = "SERVICO_INATIVO")
    PlanoResposta criar(@RequestBody PlanoRequest pedido, UsuarioAutenticado usuario) {
        long id = gestao.criar(pedido.informado(), usuario.usuarioId());
        return PlanoResposta.de(consultas.detalhe(id, true));
    }

    @PutMapping("/v1/planos/{id}")
    @Operation(
            summary = "Editar plano (ADMIN)",
            description = "Vale para contratações e renovações futuras; ciclos pagos não mudam.")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "SERVICO_INATIVO")
    PlanoResposta editar(
            @PathVariable long id, @RequestBody PlanoRequest pedido, UsuarioAutenticado usuario) {
        gestao.editar(id, pedido.informado(), usuario.usuarioId());
        return PlanoResposta.de(consultas.detalhe(id, true));
    }

    @PostMapping("/v1/planos/{id}/inativacao")
    @Operation(summary = "Inativar plano (ADMIN); as assinaturas existentes seguem")
    PlanoResposta inativar(@PathVariable long id, UsuarioAutenticado usuario) {
        gestao.mudarAtivacao(id, false, usuario.usuarioId());
        return PlanoResposta.de(consultas.detalhe(id, true));
    }

    @PostMapping("/v1/planos/{id}/reativacao")
    @Operation(summary = "Reativar plano (ADMIN)")
    PlanoResposta reativar(@PathVariable long id, UsuarioAutenticado usuario) {
        gestao.mudarAtivacao(id, true, usuario.usuarioId());
        return PlanoResposta.de(consultas.detalhe(id, true));
    }

    record ItemRequest(Long servicoId, Integer quantidadePorCiclo) {}

    record PlanoRequest(
            String nome,
            String preco,
            Integer duracaoMeses,
            Integer maxAgendamentosFuturos,
            List<ItemRequest> itens) {

        PlanoInformado informado() {
            return new PlanoInformado(
                    nome,
                    preco,
                    duracaoMeses,
                    maxAgendamentosFuturos,
                    itens == null
                            ? null
                            : itens.stream()
                                    .map(i ->
                                            i == null
                                                    ? new ItemInformado(null, null)
                                                    : new ItemInformado(
                                                            i.servicoId(), i.quantidadePorCiclo()))
                                    .toList());
        }
    }

    /** {@code quantidadePorCiclo} nulo = ilimitado. */
    record ItemResposta(long servicoId, String nome, Integer quantidadePorCiclo) {}

    record PlanoResposta(
            long id,
            String nome,
            String preco,
            int duracaoMeses,
            int maxAgendamentosFuturos,
            boolean ativo,
            List<ItemResposta> itens) {

        static PlanoResposta de(PlanoVisto v) {
            var p = v.plano();
            return new PlanoResposta(
                    p.id(),
                    p.nome(),
                    p.preco().toPlainString(),
                    p.duracaoMeses(),
                    p.maxAgendamentosFuturos(),
                    p.ativo(),
                    p.itens().stream()
                            .map(i ->
                                    new ItemResposta(
                                            i.servicoId(),
                                            v.nomesDosServicos().getOrDefault(i.servicoId(), ""),
                                            i.quantidadePorCiclo()))
                            .toList());
        }
    }
}
