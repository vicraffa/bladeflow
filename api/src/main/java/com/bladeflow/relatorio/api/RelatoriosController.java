package com.bladeflow.relatorio.api;

import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.relatorio.aplicacao.Relatorios;
import com.bladeflow.relatorio.aplicacao.Relatorios.Assinaturas;
import com.bladeflow.relatorio.aplicacao.Relatorios.Caixa;
import com.bladeflow.relatorio.aplicacao.Relatorios.Producao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Relatórios de caixa, produção e assinaturas (SPEC 3.1, P16, P27; ADR-0028). Cada visão em JSON e
 * em CSV ({@code .csv}), com as mesmas permissões e o mesmo período.
 */
@RestController
@Tag(name = "Relatórios")
class RelatoriosController {

    private static final String PERIODO =
            " Período em datas de São Paulo (de e até inclusive), no máximo 366 dias.";

    private final Relatorios relatorios;

    RelatoriosController(Relatorios relatorios) {
        this.relatorios = relatorios;
    }

    @GetMapping("/v1/relatorios/caixa")
    @Operation(
            summary = "Caixa: o que entrou (ADMIN, ATENDENTE)",
            description =
                    "Pagamentos válidos pela data do registro, por dia, unidade e forma, separando"
                            + " atendimentos de assinaturas (venda e renovação). Gorjeta à parte,"
                            + " fora do total."
                            + PERIODO)
    @ApiResponse(responseCode = "200", description = "Caixa do período")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (período)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Caixa caixa(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId) {
        return relatorios.caixa(de, ate, unidadeId);
    }

    @GetMapping("/v1/relatorios/caixa.csv")
    @Operation(summary = "Caixa em CSV (ADMIN, ATENDENTE)")
    @ApiResponse(responseCode = "200", description = "CSV do caixa")
    ResponseEntity<byte[]> caixaCsv(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId) {
        Caixa c = relatorios.caixa(de, ate, unidadeId);
        Csv csv =
                new Csv()
                        .linha(
                                "Data",
                                "Unidade",
                                "Forma",
                                "Atendimentos",
                                "Assinaturas",
                                "Total",
                                "Gorjeta",
                                "Pagamentos");
        c.linhas()
                .forEach(l ->
                        csv.linha(
                                l.data(),
                                l.unidade(),
                                Csv.forma(l.forma()),
                                Csv.dinheiro(l.atendimentos()),
                                Csv.dinheiro(l.assinaturas()),
                                Csv.dinheiro(l.total()),
                                Csv.dinheiro(l.gorjeta()),
                                l.pagamentos()));
        return csv.resposta(nome("caixa", de, ate));
    }

    @GetMapping("/v1/relatorios/producao")
    @Operation(
            summary = "Produção: atendimentos concluídos (ADMIN; BARBEIRO só a própria)",
            description =
                    "Atendimentos concluídos pela data, por barbeiro e unidade e por dia,"
                            + " separando avulso (com o desconto) de assinatura (preço gravado do"
                            + " serviço com o barbeiro). Gorjeta à parte, do barbeiro do"
                            + " atendimento. O barbeiro vê só a própria; barbeiroId é ignorado."
                            + PERIODO)
    @ApiResponse(responseCode = "200", description = "Produção do período")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (período)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Producao producao(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) Long barbeiroId,
            UsuarioAutenticado usuario) {
        return relatorios.producao(de, ate, unidadeId, barbeiroId, usuario);
    }

    @GetMapping("/v1/relatorios/producao.csv")
    @Operation(summary = "Produção em CSV, por barbeiro e unidade (ADMIN; BARBEIRO só a própria)")
    @ApiResponse(responseCode = "200", description = "CSV da produção")
    ResponseEntity<byte[]> producaoCsv(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) Long barbeiroId,
            UsuarioAutenticado usuario) {
        Producao p = relatorios.producao(de, ate, unidadeId, barbeiroId, usuario);
        Csv csv =
                new Csv()
                        .linha(
                                "Barbeiro",
                                "Unidade",
                                "Atendimentos",
                                "Avulso",
                                "Assinatura",
                                "Total",
                                "Gorjeta");
        p.porBarbeiro()
                .forEach(b ->
                        csv.linha(
                                b.barbeiro(),
                                b.unidade(),
                                b.valores().atendimentos(),
                                Csv.dinheiro(b.valores().avulso()),
                                Csv.dinheiro(b.valores().assinatura()),
                                Csv.dinheiro(b.valores().total()),
                                Csv.dinheiro(b.valores().gorjeta())));
        return csv.resposta(nome("producao", de, ate));
    }

    @GetMapping("/v1/relatorios/assinaturas")
    @Operation(
            summary = "Assinaturas: vendas, renovações, cancelamentos e créditos (ADMIN)",
            description =
                    "Por plano: em vigor no último dia do período, vendidas e renovadas (ciclo que"
                            + " começa no período), canceladas e a receita dos ciclos. Vencendo nos"
                            + " próximos 7 dias (a partir de hoje). Créditos por serviço: usados"
                            + " (concluídos), reservados (agendados) e o total dos ciclos em vigor"
                            + " no último dia."
                            + PERIODO)
    @ApiResponse(responseCode = "200", description = "Assinaturas do período")
    @ApiResponse(responseCode = "400", description = "VALIDACAO (período)")
    @ApiResponse(responseCode = "403", description = "SEM_PERMISSAO")
    Assinaturas assinaturas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId) {
        return relatorios.assinaturas(de, ate, unidadeId);
    }

    @GetMapping("/v1/relatorios/assinaturas.csv")
    @Operation(summary = "Assinaturas em CSV, por plano (ADMIN)")
    @ApiResponse(responseCode = "200", description = "CSV das assinaturas")
    ResponseEntity<byte[]> assinaturasCsv(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long unidadeId) {
        Assinaturas a = relatorios.assinaturas(de, ate, unidadeId);
        Csv csv =
                new Csv()
                        .linha(
                                "Plano",
                                "Em vigor",
                                "Vendidas",
                                "Renovadas",
                                "Canceladas",
                                "Receita");
        a.porPlano()
                .forEach(p ->
                        csv.linha(
                                p.plano(),
                                p.ativas(),
                                p.vendidas(),
                                p.renovadas(),
                                p.canceladas(),
                                Csv.dinheiro(p.receita())));
        return csv.resposta(nome("assinaturas", de, ate));
    }

    private static String nome(String visao, LocalDate de, LocalDate ate) {
        return "%s-%s-a-%s.csv".formatted(visao, de, ate);
    }
}
