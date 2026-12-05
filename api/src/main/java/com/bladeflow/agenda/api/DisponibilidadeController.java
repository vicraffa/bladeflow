package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.ConsultarDisponibilidade;
import com.bladeflow.agenda.aplicacao.ConsultarDisponibilidade.Disponibilidade;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Horários livres do dia (SPEC 4.1, P04). Para qualquer usuário autenticado. */
@RestController
@Tag(name = "Agenda")
class DisponibilidadeController {

    private final ConsultarDisponibilidade disponibilidade;

    DisponibilidadeController(ConsultarDisponibilidade disponibilidade) {
        this.disponibilidade = disponibilidade;
    }

    @GetMapping("/v1/unidades/{id}/disponibilidade")
    @Operation(
            summary = "Horários livres na grade de 15 min",
            description =
                    "Sem barbeiroId = qualquer um, com o menor preço do horário (a partir de)."
                            + " Respeita 1 h de antecedência e o horizonte de 1 mês.")
    @ApiResponse(responseCode = "200", description = "Horários e barbeiros do dia")
    @ApiResponse(responseCode = "400", description = "VALIDACAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO (unidade ou serviço)")
    @ApiResponse(
            responseCode = "422",
            description = "FORA_DO_HORIZONTE, BARBEIRO_INDISPONIVEL ou SERVICO_INATIVO")
    DisponibilidadeResposta horarios(
            @PathVariable long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam List<Long> servicoIds,
            @RequestParam(required = false) Long barbeiroId,
            @Parameter(
                            description =
                                    "Painel: o cliente que será atendido, para mostrar a cobertura da assinatura")
                    @RequestParam(required = false)
                    Long clienteId,
            UsuarioAutenticado usuario) {
        return DisponibilidadeResposta.de(
                disponibilidade.executar(id, data, servicoIds, barbeiroId),
                disponibilidade.cobertura(data, servicoIds, clienteId, usuario));
    }

    record ServicoCobertoResposta(long servicoId, boolean coberto, Integer disponivel) {}

    /** Nulo quando não há cliente (painel sem clienteId). */
    record CoberturaResposta(List<ServicoCobertoResposta> servicos, boolean limiteAtingido) {}

    record HorarioResposta(OffsetDateTime inicio, List<Long> barbeiroIds, String aPartirDe) {}

    record BarbeiroDisponivel(long id, String nome, String preco, int atendimentosNoDia) {}

    record DeForaResposta(long id, String nome, List<String> servicosQueNaoFaz) {}

    record DisponibilidadeResposta(
            LocalDate data,
            int duracaoMinutos,
            List<HorarioResposta> horarios,
            List<BarbeiroDisponivel> barbeiros,
            List<DeForaResposta> deFora,
            CoberturaResposta cobertura) {

        static DisponibilidadeResposta de(
                Disponibilidade d, ConsultarDisponibilidade.Cobertura cobertura) {
            return new DisponibilidadeResposta(
                    d.data(),
                    d.duracaoMinutos(),
                    d.horarios().stream()
                            .map(h ->
                                    new HorarioResposta(
                                            AgendamentoResposta.instante(h.inicio()),
                                            h.barbeiroIds(),
                                            h.aPartirDe().toPlainString()))
                            .toList(),
                    d.barbeiros().stream()
                            .map(b ->
                                    new BarbeiroDisponivel(
                                            b.id(),
                                            b.nome(),
                                            b.preco().toPlainString(),
                                            b.atendimentosNoDia()))
                            .toList(),
                    d.deFora().stream()
                            .map(x -> new DeForaResposta(x.id(), x.nome(), x.servicosQueNaoFaz()))
                            .toList(),
                    cobertura == null
                            ? null
                            : new CoberturaResposta(
                                    cobertura.servicos().stream()
                                            .map(s ->
                                                    new ServicoCobertoResposta(
                                                            s.servicoId(),
                                                            s.coberto(),
                                                            s.disponivel()))
                                            .toList(),
                                    cobertura.limiteAtingido()));
        }
    }
}
