package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.ConsultasDaAgenda;
import com.bladeflow.agenda.aplicacao.SemBarbeiro;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Pendência "sem barbeiro": lista, opções e atribuição pela recepção (SPEC 4.1, P36). */
@RestController
@Tag(name = "Agenda")
class SemBarbeiroController {

    private final SemBarbeiro semBarbeiro;
    private final ConsultasDaAgenda consultas;

    SemBarbeiroController(SemBarbeiro semBarbeiro, ConsultasDaAgenda consultas) {
        this.semBarbeiro = semBarbeiro;
        this.consultas = consultas;
    }

    @GetMapping("/v1/pendencias/sem-barbeiro")
    @Operation(
            summary = "Agendamentos ativos sem barbeiro (ATENDENTE, ADMIN)",
            description =
                    "Com o barbeiro anterior e o motivo (REALOCACAO, INATIVACAO, BLOQUEIO, JORNADA).")
    @ApiResponse(responseCode = "200", description = "Pendências, por início")
    List<PendenciaResposta> pendencias(@RequestParam(required = false) Long unidadeId) {
        return semBarbeiro.pendencias(unidadeId).stream().map(PendenciaResposta::de).toList();
    }

    @GetMapping("/v1/agendamentos/{id}/atribuicao/barbeiros")
    @Operation(
            summary = "Barbeiros livres para assumir o agendamento sem barbeiro (ATENDENTE, ADMIN)")
    @ApiResponse(responseCode = "200", description = "Livres e quem ficou de fora")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "STATUS_INVALIDO (já tem barbeiro)")
    SemBarbeiro.Opcoes opcoes(@PathVariable long id) {
        return semBarbeiro.opcoes(id);
    }

    @PostMapping("/v1/agendamentos/{id}/atribuicao")
    @Operation(
            summary = "Atribuir barbeiro ao agendamento sem barbeiro (ATENDENTE, ADMIN)",
            description = "Preço e crédito mantidos. Repetir com o mesmo barbeiro não tem efeito.")
    @ApiResponse(responseCode = "200", description = "Agendamento com o barbeiro")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "HORARIO_INDISPONIVEL")
    @ApiResponse(responseCode = "422", description = "BARBEIRO_INDISPONIVEL ou STATUS_INVALIDO")
    AgendamentoResposta atribuir(
            @PathVariable long id,
            @RequestBody AtribuicaoRequest pedido,
            UsuarioAutenticado usuario) {
        long atribuido = semBarbeiro.atribuir(id, pedido.barbeiroId(), usuario);
        return AgendamentoResposta.de(consultas.criado(atribuido, usuario));
    }

    record AtribuicaoRequest(Long barbeiroId) {}

    record PendenciaResposta(
            AgendamentoResposta agendamento,
            Long barbeiroAnteriorId,
            String barbeiroAnteriorNome,
            String motivo) {

        static PendenciaResposta de(SemBarbeiro.Pendencia p) {
            return new PendenciaResposta(
                    AgendamentoResposta.de(p.agendamento()),
                    p.barbeiroAnteriorId(),
                    p.barbeiroAnteriorNome(),
                    p.motivo());
        }
    }
}
