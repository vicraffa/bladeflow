package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.ConsultasDaAgenda;
import com.bladeflow.agenda.aplicacao.CriarAgendamento;
import com.bladeflow.agenda.aplicacao.CriarAgendamento.Pedido;
import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reserva, detalhe e agenda (SPEC 4.1, 6.1, 6.2; ADR-0021). */
@RestController
@Tag(name = "Agenda")
class AgendamentoController {

    private final CriarAgendamento criar;
    private final ConsultasDaAgenda consultas;

    AgendamentoController(CriarAgendamento criar, ConsultasDaAgenda consultas) {
        this.criar = criar;
        this.consultas = consultas;
    }

    @PostMapping("/v1/agendamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Criar agendamento avulso",
            description =
                    "App (CLIENTE): o cliente é sempre o da conta. Painel (ATENDENTE, ADMIN):"
                            + " informe clienteId. Sem barbeiroId = qualquer um. A origem vem do"
                            + " canal do token.")
    @ApiResponse(
            responseCode = "201",
            description = "Agendamento criado (ou o já criado com a mesma Idempotency-Key)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO (unidade, serviço ou cliente)")
    @ApiResponse(
            responseCode = "409",
            description = "HORARIO_INDISPONIVEL ou AGENDAMENTO_SOBREPOSTO_CONTA")
    @ApiResponse(
            responseCode = "422",
            description =
                    "ANTECEDENCIA_INSUFICIENTE, FORA_DO_HORIZONTE, BARBEIRO_INDISPONIVEL,"
                            + " SERVICO_INATIVO ou CHAVE_IDEMPOTENCIA_REUTILIZADA")
    AgendamentoResposta criar(
            @RequestBody AgendamentoRequest pedido,
            @Parameter(
                            description =
                                    "UUID gerado ao abrir o formulário; repetir o envio devolve o mesmo agendamento")
                    @RequestHeader(name = "Idempotency-Key", required = false)
                    String chave,
            UsuarioAutenticado usuario) {
        long id =
                criar.executar(
                        new Pedido(
                                pedido.unidadeId(),
                                pedido.servicoIds(),
                                pedido.barbeiroId(),
                                pedido.inicio() == null ? null : pedido.inicio().toInstant(),
                                pedido.clienteId()),
                        uuid(chave),
                        usuario);
        return AgendamentoResposta.de(consultas.criado(id, usuario));
    }

    @GetMapping("/v1/agendamentos/{id}")
    @Operation(summary = "Detalhe do agendamento (recepção; barbeiro só os dele)")
    @ApiResponse(responseCode = "200", description = "Agendamento")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AgendamentoResposta detalhe(@PathVariable long id, UsuarioAutenticado usuario) {
        return AgendamentoResposta.de(consultas.detalhe(id, usuario));
    }

    @GetMapping("/v1/agenda")
    @Operation(
            summary = "Agenda do período (dias de São Paulo, até 31)",
            description = "Barbeiro: só a própria agenda, sem o telefone do cliente.")
    @ApiResponse(responseCode = "200", description = "Agendamentos do período")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (período)")
    List<AgendamentoResposta> agenda(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) Long barbeiroId,
            UsuarioAutenticado usuario) {
        return consultas.agenda(inicio, fim, unidadeId, barbeiroId, usuario).stream()
                .map(AgendamentoResposta::de)
                .toList();
    }

    @GetMapping("/v1/me/agendamentos")
    @Operation(summary = "Meus agendamentos (cliente): próximos ou histórico, paginados")
    @ApiResponse(responseCode = "200", description = "Página de agendamentos")
    Pagina<AgendamentoResposta> meus(
            @RequestParam(defaultValue = "PROXIMOS") ConsultasDaAgenda.Periodo periodo,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho,
            UsuarioAutenticado usuario) {
        return consultas.meus(usuario, periodo, pagina, tamanho).map(AgendamentoResposta::de);
    }

    @GetMapping("/v1/me/agendamentos/{id}")
    @Operation(summary = "Um agendamento meu (cliente); o de outro cliente responde 404")
    @ApiResponse(responseCode = "200", description = "Agendamento")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AgendamentoResposta meu(@PathVariable long id, UsuarioAutenticado usuario) {
        return AgendamentoResposta.de(consultas.meu(id, usuario));
    }

    private static UUID uuid(String chave) {
        if (chave == null || chave.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(chave.strip());
        } catch (IllegalArgumentException erro) {
            throw new EntradaInvalidaException("Idempotency-Key", "Use um UUID.");
        }
    }

    record AgendamentoRequest(
            Long unidadeId,
            List<Long> servicoIds,
            Long barbeiroId,
            OffsetDateTime inicio,
            Long clienteId) {}
}
