package com.bladeflow.assinatura.api;

import com.bladeflow.assinatura.PagamentoDoCiclo;
import com.bladeflow.assinatura.PagamentoDoCiclo.Forma;
import com.bladeflow.assinatura.aplicacao.Assinaturas;
import com.bladeflow.assinatura.aplicacao.Assinaturas.Contratacao;
import com.bladeflow.assinatura.aplicacao.Assinaturas.Renovacao;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura.AssinaturaVista;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura.CicloVisto;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura.Filtro;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura.SaldoVisto;
import com.bladeflow.assinatura.aplicacao.ConsultasDeAssinatura.Situacao;
import com.bladeflow.compartilhado.Fuso;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Assinaturas (SPEC 4.4, 4.6, P29, P37): contratar, renovar e cancelar só o ADMIN; a recepção lê
 * tudo; o cliente lê a própria em {@code /v1/me/assinatura}.
 */
@RestController
@Tag(name = "Assinatura")
class AssinaturaController {

    private static final String CHAVE =
            "UUID gerado ao abrir o formulário; repetir o envio devolve a mesma assinatura";

    private final Assinaturas assinaturas;
    private final ConsultasDeAssinatura consultas;

    AssinaturaController(Assinaturas assinaturas, ConsultasDeAssinatura consultas) {
        this.assinaturas = assinaturas;
        this.consultas = consultas;
    }

    @PostMapping("/v1/assinaturas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Contratar assinatura (ADMIN), com o pagamento do ciclo 1",
            description = "Valor = preço atual do plano. Uma ativa por cliente.")
    @ApiResponse(
            responseCode = "201",
            description = "Assinatura contratada (ou a já contratada com a mesma chave)")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO (cliente ou unidade)")
    @ApiResponse(responseCode = "409", description = "ASSINATURA_ATIVA_EXISTENTE")
    @ApiResponse(
            responseCode = "422",
            description = "PLANO_INDISPONIVEL ou CHAVE_IDEMPOTENCIA_REUTILIZADA")
    AssinaturaResposta contratar(
            @RequestBody ContratacaoRequest pedido,
            @Parameter(description = CHAVE)
                    @RequestHeader(name = "Idempotency-Key", required = false)
                    String chave,
            UsuarioAutenticado usuario) {
        long id =
                assinaturas.contratar(
                        new Contratacao(
                                pedido.clienteId(),
                                pedido.planoId(),
                                pedido.unidadeId(),
                                pedido.forma()),
                        uuid(chave),
                        usuario.usuarioId());
        return AssinaturaResposta.de(consultas.detalhe(id));
    }

    @PostMapping("/v1/assinaturas/{id}/renovacao")
    @Operation(
            summary = "Renovar (ADMIN), com o pagamento do ciclo",
            description =
                    "numeroCiclo = o próximo. Antecipada começa no fim do ciclo atual; expirada"
                            + " recomeça hoje e redefine a data base. No máximo um ciclo futuro.")
    @ApiResponse(responseCode = "200", description = "Assinatura renovada")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(
            responseCode = "409",
            description = "CICLO_DIVERGENTE ou ASSINATURA_ATIVA_EXISTENTE")
    @ApiResponse(
            responseCode = "422",
            description =
                    "CANCELAMENTO_AGENDADO, STATUS_INVALIDO ou CHAVE_IDEMPOTENCIA_REUTILIZADA")
    AssinaturaResposta renovar(
            @PathVariable long id,
            @RequestBody RenovacaoDeAssinaturaRequest pedido,
            @Parameter(description = CHAVE)
                    @RequestHeader(name = "Idempotency-Key", required = false)
                    String chave,
            UsuarioAutenticado usuario) {
        assinaturas.renovar(
                id,
                new Renovacao(pedido.numeroCiclo(), pedido.unidadeId(), pedido.forma()),
                uuid(chave),
                usuario.usuarioId());
        return AssinaturaResposta.de(consultas.detalhe(id));
    }

    @PostMapping("/v1/assinaturas/{id}/cancelamento")
    @Operation(
            summary = "Agendar o cancelamento para o fim do ciclo (ADMIN); repetir não tem efeito")
    @ApiResponse(responseCode = "200", description = "Assinatura com cancelamento agendado")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "STATUS_INVALIDO")
    AssinaturaResposta cancelar(@PathVariable long id, UsuarioAutenticado usuario) {
        assinaturas.cancelar(id, usuario.usuarioId());
        return AssinaturaResposta.de(consultas.detalhe(id));
    }

    @DeleteMapping("/v1/assinaturas/{id}/cancelamento")
    @Operation(summary = "Desfazer o cancelamento agendado (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Cancelamento desfeito (ou não havia)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    @ApiResponse(responseCode = "422", description = "STATUS_INVALIDO")
    ResponseEntity<Void> desfazer(@PathVariable long id, UsuarioAutenticado usuario) {
        assinaturas.desfazerCancelamento(id, usuario.usuarioId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/v1/assinaturas")
    @Operation(summary = "Assinaturas ativas ou vencendo na semana (ADMIN, ATENDENTE)")
    List<AssinaturaResposta> lista(@RequestParam(defaultValue = "ATIVAS") Filtro filtro) {
        return consultas.lista(filtro).stream().map(AssinaturaResposta::de).toList();
    }

    @GetMapping("/v1/assinaturas/{id}")
    @Operation(summary = "Assinatura com ciclos e saldos (ADMIN, ATENDENTE)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AssinaturaResposta detalhe(@PathVariable long id) {
        return AssinaturaResposta.de(consultas.detalhe(id));
    }

    @GetMapping("/v1/assinaturas/{id}/ciclos")
    @Operation(summary = "Todos os ciclos da assinatura, do mais recente (ADMIN, ATENDENTE)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    List<CicloResposta> ciclos(@PathVariable long id) {
        return consultas.ciclos(id).stream().map(CicloResposta::de).toList();
    }

    @GetMapping("/v1/clientes/{id}/assinatura")
    @Operation(summary = "Assinatura do cliente: a ativa ou a mais recente (ADMIN, ATENDENTE)")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AssinaturaResposta doCliente(@PathVariable long id) {
        return AssinaturaResposta.de(consultas.doCliente(id));
    }

    @GetMapping("/v1/me/assinatura")
    @Operation(summary = "Minha assinatura (cliente): a ativa ou a mais recente")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO")
    AssinaturaResposta minha(UsuarioAutenticado usuario) {
        return AssinaturaResposta.de(consultas.minha(usuario));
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

    record ContratacaoRequest(Long clienteId, Long planoId, Long unidadeId, Forma forma) {}

    record RenovacaoDeAssinaturaRequest(Integer numeroCiclo, Long unidadeId, Forma forma) {}

    /** {@code total} e {@code disponivel} nulos = ilimitado. */
    record SaldoResposta(
            long servicoId,
            String nome,
            Integer total,
            int reservado,
            int usado,
            Integer disponivel) {

        static SaldoResposta de(SaldoVisto s) {
            return new SaldoResposta(
                    s.servicoId(), s.nome(), s.total(), s.reservado(), s.usado(), s.disponivel());
        }
    }

    record CicloResposta(
            long id,
            int numero,
            LocalDate inicio,
            LocalDate fim,
            LocalDate validoAte,
            String precoPago,
            List<SaldoResposta> saldos,
            PagamentoDoCicloResposta pagamento) {

        static CicloResposta de(CicloVisto c) {
            return c == null
                    ? null
                    : new CicloResposta(
                            c.id(),
                            c.numero(),
                            c.inicio(),
                            c.fim(),
                            c.validoAte(),
                            c.precoPago().toPlainString(),
                            c.saldos().stream().map(SaldoResposta::de).toList(),
                            PagamentoDoCicloResposta.de(c.pagamento()));
        }
    }

    /** Pagamento válido do ciclo; nulo se não há (o ADMIN corrige forma e gorjeta, P39). */
    record PagamentoDoCicloResposta(
            long id, Forma forma, String valor, String gorjeta, java.time.Instant registradoEm) {

        static PagamentoDoCicloResposta de(PagamentoDoCiclo.PagamentoDoCicloVisto p) {
            return p == null
                    ? null
                    : new PagamentoDoCicloResposta(
                            p.id(),
                            p.forma(),
                            p.valor().toPlainString(),
                            p.gorjeta().toPlainString(),
                            p.registradoEm());
        }
    }

    /**
     * @param fim de cada ciclo é exclusivo; {@code validoAte} é o último dia válido
     */
    record AssinaturaResposta(
            long id,
            long clienteId,
            String clienteNome,
            long planoId,
            String planoNome,
            int maxAgendamentosFuturos,
            String status,
            Situacao situacao,
            LocalDate dataBase,
            OffsetDateTime cancelamentoAgendadoEm,
            LocalDate validoAte,
            CicloResposta cicloAtual,
            CicloResposta cicloFuturo) {

        static AssinaturaResposta de(AssinaturaVista a) {
            return new AssinaturaResposta(
                    a.id(),
                    a.clienteId(),
                    a.clienteNome(),
                    a.planoId(),
                    a.planoNome(),
                    a.maxAgendamentosFuturos(),
                    a.status(),
                    a.situacao(),
                    a.dataBase(),
                    a.cancelamentoAgendadoEm() == null
                            ? null
                            : a.cancelamentoAgendadoEm().atZone(Fuso.SAO_PAULO).toOffsetDateTime(),
                    a.validoAte(),
                    CicloResposta.de(a.cicloAtual()),
                    CicloResposta.de(a.cicloFuturo()));
        }
    }
}
