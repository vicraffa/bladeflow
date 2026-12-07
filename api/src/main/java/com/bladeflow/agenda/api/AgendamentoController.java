package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.ConsultasDaAgenda;
import com.bladeflow.agenda.aplicacao.CriarAgendamento;
import com.bladeflow.agenda.aplicacao.CriarAgendamento.Pedido;
import com.bladeflow.agenda.aplicacao.MudancasDoAgendamento;
import com.bladeflow.agenda.dominio.MotivoCancelamento;
import com.bladeflow.agenda.dominio.Status;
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
import org.springframework.web.bind.annotation.PatchMapping;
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
    private final MudancasDoAgendamento mudancas;

    AgendamentoController(
            CriarAgendamento criar, ConsultasDaAgenda consultas, MudancasDoAgendamento mudancas) {
        this.criar = criar;
        this.consultas = consultas;
        this.mudancas = mudancas;
    }

    @PostMapping("/v1/agendamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Criar agendamento avulso",
            description =
                    "App (CLIENTE): o cliente é sempre o da conta. Painel (ATENDENTE, ADMIN):"
                            + " informe clienteId. Sem barbeiroId = qualquer um. A origem vem do"
                            + " canal do token. Encaixe (painel): encaixe=true, barbeiroId e, fora"
                            + " da jornada ou em bloqueio, confirmoEncaixe=true.")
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
                            + " SERVICO_INATIVO, CHAVE_IDEMPOTENCIA_REUTILIZADA; no encaixe,"
                            + " ENCAIXE_SO_NO_PAINEL, FORA_DO_FUNCIONAMENTO ou"
                            + " CONFIRMACAO_NECESSARIA (com avisos)")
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
                                pedido.clienteId(),
                                Boolean.TRUE.equals(pedido.encaixe()),
                                Boolean.TRUE.equals(pedido.confirmoEncaixe()),
                                Boolean.TRUE.equals(pedido.avulso())),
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

    @GetMapping("/v1/clientes/{id}/agendamentos")
    @Operation(summary = "Histórico do cliente (recepção): todos os agendamentos, paginados")
    @ApiResponse(responseCode = "200", description = "Página de agendamentos")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    Pagina<AgendamentoResposta> doCliente(
            @PathVariable long id,
            @RequestParam(required = false) Integer pagina,
            @RequestParam(required = false) Integer tamanho) {
        return consultas.doCliente(id, pagina, tamanho).map(AgendamentoResposta::de);
    }

    @GetMapping("/v1/me/agendamentos/{id}")
    @Operation(summary = "Um agendamento meu (cliente); o de outro cliente responde 404")
    @ApiResponse(responseCode = "200", description = "Agendamento")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AgendamentoResposta meu(@PathVariable long id, UsuarioAutenticado usuario) {
        return AgendamentoResposta.de(consultas.meu(id, usuario));
    }

    @PostMapping("/v1/agendamentos/{id}/cancelamento")
    @Operation(
            summary = "Cancelar pela recepção (ATENDENTE, ADMIN)",
            description =
                    "Motivo CLIENTE ou BARBEARIA. devolverMesmoAssim (crédito fora do prazo) só"
                            + " para o ADMIN. Repetir devolve o estado atual, sem efeito.")
    @ApiResponse(responseCode = "200", description = "Cancelado (ou já estava)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (motivo)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "STATUS_INVALIDO")
    CancelamentoResposta cancelar(
            @PathVariable long id,
            @RequestBody CancelamentoRequest pedido,
            UsuarioAutenticado usuario) {
        return cancelamento(
                mudancas.cancelarPelaEquipe(
                        id,
                        pedido.motivo(),
                        Boolean.TRUE.equals(pedido.devolverMesmoAssim()),
                        usuario),
                usuario);
    }

    @PostMapping("/v1/me/agendamentos/{id}/cancelamento")
    @Operation(
            summary = "Cancelar um agendamento meu (cliente), antes do início",
            description = "O de outro cliente responde 404. Repetir devolve o estado atual.")
    @ApiResponse(responseCode = "200", description = "Cancelado (ou já estava)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "JA_COMECOU ou STATUS_INVALIDO")
    CancelamentoResposta cancelarMeu(@PathVariable long id, UsuarioAutenticado usuario) {
        return cancelamento(mudancas.cancelarPeloCliente(id, usuario), usuario);
    }

    @PatchMapping("/v1/agendamentos/{id}/status")
    @Operation(
            summary = "Concluir, não compareceu ou cancelar (ATENDENTE, ADMIN)",
            description =
                    "De AGENDADO, concluir e não compareceu só depois do início; de"
                            + " NAO_ATUALIZADO, é a correção. CANCELADO pede o motivo. Status"
                            + " finais não mudam.")
    @ApiResponse(responseCode = "200", description = "Status atual")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "ANTES_DO_INICIO ou STATUS_INVALIDO")
    AgendamentoResposta alterarStatus(
            @PathVariable long id, @RequestBody StatusRequest pedido, UsuarioAutenticado usuario) {
        long alterado =
                mudancas.alterarStatus(
                        id,
                        pedido.status(),
                        pedido.motivo(),
                        Boolean.TRUE.equals(pedido.devolverMesmoAssim()),
                        usuario);
        return AgendamentoResposta.de(consultas.criado(alterado, usuario));
    }

    private CancelamentoResposta cancelamento(
            MudancasDoAgendamento.Cancelamento feito, UsuarioAutenticado usuario) {
        return new CancelamentoResposta(
                AgendamentoResposta.de(consultas.criado(feito.agendamentoId(), usuario)),
                feito.dentroDoPrazo(),
                feito.devolveCredito());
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
            Long clienteId,
            Boolean encaixe,
            Boolean confirmoEncaixe,
            Boolean avulso) {}

    record CancelamentoRequest(MotivoCancelamento motivo, Boolean devolverMesmoAssim) {}

    record StatusRequest(Status status, MotivoCancelamento motivo, Boolean devolverMesmoAssim) {}

    /**
     * @param dentroDoPrazo cancelado com pelo menos a antecedência da unidade
     * @param devolveCredito se o crédito de assinatura volta (SPEC 4.3)
     */
    record CancelamentoResposta(
            AgendamentoResposta agendamento, boolean dentroDoPrazo, boolean devolveCredito) {}
}
