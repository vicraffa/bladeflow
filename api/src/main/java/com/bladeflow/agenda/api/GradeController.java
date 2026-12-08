package com.bladeflow.agenda.api;

import com.bladeflow.agenda.aplicacao.GradeDoDia;
import com.bladeflow.agenda.dominio.Horarios.Faixa;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Moldura da grade do dia para o painel: funcionamento, expediente e bloqueios. */
@RestController
@Tag(name = "Agenda")
class GradeController {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final GradeDoDia grade;

    GradeController(GradeDoDia grade) {
        this.grade = grade;
    }

    @GetMapping("/v1/agenda/grade")
    @Operation(
            summary = "Moldura da grade do dia (ATENDENTE, ADMIN)",
            description =
                    "Funcionamento da unidade na data (com a exceção aplicada; vazio = fechada) e,"
                            + " por barbeiro ativo, o expediente (funcionamento ∩ jornada) e os"
                            + " bloqueios com o motivo. Horas de parede de São Paulo, HH:mm.")
    @ApiResponse(responseCode = "200", description = "Moldura do dia")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    @ApiResponse(responseCode = "404", description = "NAO_ENCONTRADO (unidade)")
    GradeResposta grade(
            @RequestParam long unidadeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return resposta(grade.executar(unidadeId, data));
    }

    @GetMapping("/v1/me/grade")
    @Operation(
            summary = "Moldura do meu dia (BARBEIRO)",
            description =
                    "A mesma moldura de /v1/agenda/grade, só com a coluna do barbeiro logado, na"
                            + " unidade atual dele. Sem cadastro de barbeiro ativo, funcionamento e"
                            + " barbeiros vêm vazios.")
    @ApiResponse(responseCode = "200", description = "Moldura do dia do barbeiro")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    GradeResposta minhaGrade(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            UsuarioAutenticado usuario) {
        return resposta(grade.doBarbeiro(usuario.usuarioId(), data));
    }

    private static GradeResposta resposta(GradeDoDia.Grade g) {
        return new GradeResposta(
                g.data(),
                faixas(g.funcionamento()),
                g.barbeiros().stream()
                        .map(c ->
                                new ColunaDaGrade(
                                        c.id(),
                                        c.nome(),
                                        faixas(c.expediente()),
                                        c.bloqueios().stream()
                                                .map(b ->
                                                        new BloqueioDaGrade(
                                                                AgendamentoResposta.instante(
                                                                        b.inicio()),
                                                                AgendamentoResposta.instante(
                                                                        b.fim()),
                                                                b.motivo()))
                                                .toList()))
                        .toList());
    }

    private static List<FaixaDaGrade> faixas(List<Faixa> faixas) {
        return faixas.stream()
                .map(f -> new FaixaDaGrade(HORA.format(f.inicio()), HORA.format(f.fim())))
                .toList();
    }

    record FaixaDaGrade(String inicio, String fim) {}

    record BloqueioDaGrade(OffsetDateTime inicio, OffsetDateTime fim, String motivo) {}

    record ColunaDaGrade(
            long id, String nome, List<FaixaDaGrade> expediente, List<BloqueioDaGrade> bloqueios) {}

    record GradeResposta(
            LocalDate data, List<FaixaDaGrade> funcionamento, List<ColunaDaGrade> barbeiros) {}
}
