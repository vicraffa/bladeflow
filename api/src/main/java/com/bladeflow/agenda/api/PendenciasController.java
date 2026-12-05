package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.PendenciasDaRecepcao;
import com.bladeflow.compartilhado.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Pendência "não atualizado" e contagem das três abas (painel-v1.md, P01). */
@RestController
@Tag(name = "Agenda")
class PendenciasController {

    private final PendenciasDaRecepcao pendencias;

    PendenciasController(PendenciasDaRecepcao pendencias) {
        this.pendencias = pendencias;
    }

    @GetMapping("/v1/pendencias/nao-atualizado")
    @Operation(
            summary = "Agendamentos em NAO_ATUALIZADO, para corrigir (ATENDENTE, ADMIN)",
            description = "Paginada, por início. Sem unidadeId = todas.")
    @ApiResponse(responseCode = "200", description = "Página de agendamentos")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (pagina, tamanho)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Pagina<AgendamentoResposta> naoAtualizados(
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return pendencias.naoAtualizados(unidadeId, pagina, tamanho).map(AgendamentoResposta::de);
    }

    @GetMapping("/v1/pendencias/contagem")
    @Operation(
            summary = "Quantas pendências há em cada aba (ATENDENTE, ADMIN)",
            description =
                    "total é a soma das três, para o contador do menu. Sem unidadeId = todas.")
    @ApiResponse(responseCode = "200", description = "Contagens")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    ContagemResposta contagem(@RequestParam(required = false) Long unidadeId) {
        PendenciasDaRecepcao.Contagem c = pendencias.contagem(unidadeId);
        return new ContagemResposta(
                c.semPagamento(), c.naoAtualizado(), c.semBarbeiro(), c.total());
    }

    record ContagemResposta(long semPagamento, long naoAtualizado, long semBarbeiro, long total) {}
}
