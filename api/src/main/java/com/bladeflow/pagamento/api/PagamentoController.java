package com.bladeflow.pagamento.api;

import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.pagamento.aplicacao.PagamentosDoAtendimento;
import com.bladeflow.pagamento.aplicacao.PagamentosDoAtendimento.Correcao;
import com.bladeflow.pagamento.aplicacao.PagamentosDoAtendimento.PagamentoVisto;
import com.bladeflow.pagamento.dominio.Forma;
import com.bladeflow.pagamento.infra.PagamentosJdbc.Pagamento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** Pagamento do atendimento: registrar, desconto, corrigir, anular e histórico (SPEC 4.5, P39). */
@RestController
@Tag(name = "Pagamento")
class PagamentoController {

    private final PagamentosDoAtendimento pagamentos;

    PagamentoController(PagamentosDoAtendimento pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping("/v1/agendamentos/{id}/pagamentos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Registrar o pagamento do atendimento (ATENDENTE, ADMIN)",
            description =
                    "O valor é o devido (itens avulsos menos o desconto), calculado pela API. Uma"
                            + " forma; gorjeta opcional, na mesma forma. A partir do início do"
                            + " atendimento.")
    @ApiResponse(
            responseCode = "201",
            description = "Pagamento (ou o já registrado com a mesma Idempotency-Key)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "PAGAMENTO_JA_REGISTRADO")
    @ApiResponse(
            responseCode = "422",
            description =
                    "STATUS_SEM_PAGAMENTO, ANTES_DO_INICIO, SEM_VALOR_DEVIDO ou"
                            + " CHAVE_IDEMPOTENCIA_REUTILIZADA")
    PagamentoResposta registrar(
            @PathVariable long id,
            @RequestBody RegistroRequest pedido,
            @Parameter(description = "UUID gerado ao abrir o diálogo")
                    @RequestHeader(name = "Idempotency-Key", required = false)
                    String chave,
            UsuarioAutenticado usuario) {
        long pagamento =
                pagamentos.registrar(
                        id,
                        pedido.forma(),
                        dinheiro("gorjeta", pedido.gorjeta()),
                        uuid(chave),
                        usuario);
        return PagamentoResposta.de(pagamentos.pagamento(pagamento));
    }

    @GetMapping("/v1/agendamentos/{id}/pagamentos")
    @Operation(
            summary =
                    "Pagamentos do atendimento, inclusive anulados, com as correções"
                            + " (ATENDENTE, ADMIN)")
    @ApiResponse(responseCode = "200", description = "Do mais antigo para o mais novo")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    List<PagamentoResposta> historico(@PathVariable long id) {
        return pagamentos.doAgendamento(id).stream().map(PagamentoResposta::de).toList();
    }

    @PutMapping("/v1/agendamentos/{id}/desconto")
    @Operation(
            summary = "Desconto do atendimento antes do pagamento (ATENDENTE, ADMIN)",
            description =
                    "De 0 até a soma dos itens avulsos. Com pagamento válido, use a correção do"
                            + " pagamento.")
    @ApiResponse(responseCode = "204", description = "Desconto gravado")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "PAGAMENTO_JA_REGISTRADO")
    @ApiResponse(responseCode = "422", description = "STATUS_SEM_PAGAMENTO")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desconto(
            @PathVariable long id,
            @RequestBody DescontoRequest pedido,
            UsuarioAutenticado usuario) {
        pagamentos.alterarDesconto(
                id, dinheiro("desconto", pedido.desconto()), pedido.motivoDesconto(), usuario);
    }

    @PatchMapping("/v1/pagamentos/{id}")
    @Operation(
            summary = "Corrigir forma, gorjeta ou desconto (ATENDENTE, ADMIN)",
            description =
                    "Motivo obrigatório (3 a 200, sem dados pessoais). Mudando o desconto, o valor"
                            + " acompanha o novo valor devido. Pagamento de assinatura: só ADMIN,"
                            + " sem desconto.")
    @ApiResponse(responseCode = "200", description = "Pagamento atual")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "409", description = "PAGAMENTO_ANULADO")
    @ApiResponse(responseCode = "422", description = "SEM_VALOR_DEVIDO")
    PagamentoResposta corrigir(
            @PathVariable long id,
            @RequestBody CorrecaoRequest pedido,
            UsuarioAutenticado usuario) {
        pagamentos.corrigir(
                id,
                new Correcao(
                        pedido.forma(),
                        dinheiro("gorjeta", pedido.gorjeta()),
                        dinheiro("desconto", pedido.desconto()),
                        pedido.motivoDesconto(),
                        pedido.motivo()),
                usuario);
        return PagamentoResposta.de(pagamentos.pagamento(id));
    }

    @PostMapping("/v1/pagamentos/{id}/anulacao")
    @Operation(
            summary = "Anular o pagamento lançado por engano (ATENDENTE, ADMIN)",
            description =
                    "Não apaga: deixa de contar nos totais e libera um novo registro. Repetir"
                            + " devolve o estado atual.")
    @ApiResponse(responseCode = "200", description = "Pagamento anulado")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (motivo)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "ANULACAO_DE_CICLO_INDISPONIVEL")
    PagamentoResposta anular(
            @PathVariable long id,
            @RequestBody AnulacaoRequest pedido,
            UsuarioAutenticado usuario) {
        pagamentos.anular(id, pedido.motivo(), usuario);
        return PagamentoResposta.de(pagamentos.pagamento(id));
    }

    private static BigDecimal dinheiro(String campo, String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return new BigDecimal(valor.strip());
        } catch (NumberFormatException erro) {
            throw new EntradaInvalidaException(campo, "Use um valor como \"10.00\".");
        }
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

    record RegistroRequest(Forma forma, String gorjeta) {}

    record DescontoRequest(String desconto, String motivoDesconto) {}

    record CorrecaoRequest(
            Forma forma, String gorjeta, String desconto, String motivoDesconto, String motivo) {}

    record AnulacaoRequest(String motivo) {}

    record CorrecaoResposta(
            OffsetDateTime ocorridoEm,
            Long usuarioId,
            String usuarioNome,
            String motivo,
            JsonNode antes,
            JsonNode depois) {}

    /**
     * {@code agendamentoId} ou {@code cicloId}; anulado quando {@code anuladoEm} vem preenchido.
     */
    record PagamentoResposta(
            long id,
            long unidadeId,
            Long agendamentoId,
            Long cicloId,
            String valor,
            String gorjeta,
            Forma forma,
            OffsetDateTime registradoEm,
            long registradoPor,
            String registradoPorNome,
            OffsetDateTime anuladoEm,
            Long anuladoPor,
            String anuladoPorNome,
            String motivoAnulacao,
            List<CorrecaoResposta> correcoes) {

        static PagamentoResposta de(PagamentoVisto visto) {
            Pagamento p = visto.pagamento();
            return new PagamentoResposta(
                    p.id(),
                    p.unidadeId(),
                    p.agendamentoId(),
                    p.cicloId(),
                    p.valor().toPlainString(),
                    p.gorjeta().toPlainString(),
                    p.forma(),
                    instante(p.registradoEm()),
                    p.registradoPor(),
                    visto.registradoPorNome(),
                    instante(p.anuladoEm()),
                    p.anuladoPor(),
                    visto.anuladoPorNome(),
                    p.motivoAnulacao(),
                    visto.correcoes().stream()
                            .map(c ->
                                    new CorrecaoResposta(
                                            instante(c.ocorridoEm()),
                                            c.usuarioId(),
                                            c.usuarioNome(),
                                            c.motivo(),
                                            c.antes(),
                                            c.depois()))
                            .toList());
        }

        private static OffsetDateTime instante(Instant instante) {
            return instante == null ? null : instante.atZone(Fuso.SAO_PAULO).toOffsetDateTime();
        }
    }
}
