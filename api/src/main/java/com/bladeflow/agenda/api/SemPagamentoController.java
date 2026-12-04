package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.SemPagamento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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
            description = "aReceber é a soma dos valores devidos. Sem unidadeId = todas.")
    @ApiResponse(responseCode = "200", description = "Pendências, por início")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    PendenciasResposta pendencias(@RequestParam(required = false) Long unidadeId) {
        SemPagamento.Pendencias pendencias = semPagamento.pendencias(unidadeId);
        return new PendenciasResposta(
                pendencias.aReceber().toPlainString(),
                pendencias.agendamentos().stream().map(AgendamentoResposta::de).toList());
    }

    record PendenciasResposta(String aReceber, List<AgendamentoResposta> agendamentos) {}
}
