package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.SemPagamento;
import com.bladeflow.compartilhado.Pagina;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Pendência "sem pagamento": concluídos com valor devido e sem pagamento válido (SPEC 4.5). */
@RestController
@Tag(name = "Pagamento")
class SemPagamentoController {

    private final SemPagamento semPagamento;

    SemPagamentoController(SemPagamento semPagamento) {
        this.semPagamento = semPagamento;
    }

    @GetMapping("/v1/pendencias/sem-pagamento")
    @Operation(
            summary = "Atendimentos concluídos sem pagamento (ATENDENTE, ADMIN)",
            description =
                    "Paginada, por início. aReceber soma os valores devidos de todas as páginas."
                            + " Sem unidadeId = todas.")
    @ApiResponse(responseCode = "200", description = "Pendências")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (pagina, tamanho)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    PendenciasResposta pendencias(
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        SemPagamento.Pendencias pendencias = semPagamento.pendencias(unidadeId, pagina, tamanho);
        return new PendenciasResposta(
                pendencias.aReceber().toPlainString(),
                pendencias.agendamentos().map(AgendamentoResposta::de));
    }

    record PendenciasResposta(String aReceber, Pagina<AgendamentoResposta> agendamentos) {}
}
