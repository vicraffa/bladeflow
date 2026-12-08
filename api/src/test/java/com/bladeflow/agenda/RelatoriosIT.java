package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Relatórios de caixa, produção e assinaturas (SPEC 3.1, P16, P27; ADR-0028). Relógio: sexta 04/12
 * 10:00, quando a assinatura é vendida no Pix (R$ 99,90). Na segunda 07/12, com a Ana: um Corte
 * avulso às 10:00 (R$ 40, pago no Pix com R$ 5 de gorjeta às 22:30) e um Corte coberto pela
 * assinatura às 11:00; com o Bruno, um Corte às 10:00 (R$ 50) pago e anulado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class RelatoriosIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private String atendente;
    private String admin;
    private long avulso;
    private long coberto;
    private long doBruno;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 41);
        atendente = cenario.equipe("ATENDENTE");
        CenarioDaAgenda.Cliente semAssinatura = cenario.cliente();
        CenarioDaAgenda.Cliente assinante = cenario.cliente();
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        new AssinaturaDoCenario(cenario).contratar(assinante.id(), 4, 2);

        avulso = cenario.id(cenario.agendar(semAssinatura.token(), SEGUNDA, "10:00", cenario.ana));
        coberto = cenario.id(cenario.agendar(assinante.token(), SEGUNDA, "11:00", cenario.ana));
        doBruno = cenario.id(cenario.agendar(outro.token(), SEGUNDA, "10:00", cenario.bruno));

        relogio.avancar(Duration.ofDays(3).plusHours(2)); // segunda 12:00
        entrarDeNovo();
        concluir(avulso);
        concluir(coberto);
        concluir(doBruno);
        long anulado = pagar(doBruno, "DINHEIRO", null);
        cenario.apoio.post(
                atendente,
                "/v1/pagamentos/" + anulado + "/anulacao",
                Map.of("motivo", "Lançado errado"));
        relogio.avancar(Duration.ofHours(10).plusMinutes(30)); // segunda 22:30 (01:30 UTC de terça)
        entrarDeNovo();
        pagar(avulso, "PIX", "5.00");
    }

    @Test
    void caixaPelaDataDoPagamentoEmSaoPauloSemAnulado() throws Exception {
        JsonNode caixa = corpo(atendente, "caixa", "2026-12-04", SEGUNDA);

        JsonNode totais = caixa.get("totais");
        assertThat(totais.get("atendimentos").asString()).isEqualTo("40.00");
        assertThat(totais.get("assinaturas").asString()).isEqualTo("99.90");
        assertThat(totais.get("total").asString()).isEqualTo("139.90");
        assertThat(totais.get("gorjeta").asString()).isEqualTo("5.00");
        assertThat(totais.get("pagamentos").asLong()).isEqualTo(2);
        assertThat(caixa.get("linhas")).hasSize(2);
        JsonNode doDia = caixa.get("linhas").get(1);
        assertThat(doDia.get("data").asString()).isEqualTo(SEGUNDA);
        assertThat(doDia.get("forma").asString()).isEqualTo("PIX");
        assertThat(caixa.get("porForma")).hasSize(1);
        assertThat(caixa.get("porForma").get(0).get("total").asString()).isEqualTo("139.90");

        // Terça (UTC) não tem nada: o pagamento das 22:30 é de segunda em São Paulo.
        assertThat(corpo(atendente, "caixa", "2026-12-08", "2026-12-08").get("linhas")).isEmpty();
    }

    @Test
    void producaoSeparaAvulsoDeAssinaturaComGorjetaDoBarbeiro() throws Exception {
        JsonNode producao = corpo(admin, "producao", SEGUNDA, SEGUNDA);

        JsonNode totais = producao.get("totais");
        assertThat(totais.get("atendimentos").asLong()).isEqualTo(3);
        assertThat(totais.get("avulso").asString()).isEqualTo("90.00");
        assertThat(totais.get("assinatura").asString()).isEqualTo("40.00");
        assertThat(totais.get("total").asString()).isEqualTo("130.00");
        assertThat(totais.get("gorjeta").asString()).isEqualTo("5.00");
        JsonNode ana = barbeiro(producao, cenario.ana);
        assertThat(ana.get("valores").get("atendimentos").asLong()).isEqualTo(2);
        assertThat(ana.get("valores").get("avulso").asString()).isEqualTo("40.00");
        assertThat(ana.get("valores").get("assinatura").asString()).isEqualTo("40.00");
        assertThat(ana.get("valores").get("gorjeta").asString()).isEqualTo("5.00");
        assertThat(producao.get("porDia")).hasSize(1);

        JsonNode soBruno =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                admin,
                                rota("producao", SEGUNDA, SEGUNDA)
                                        + "&barbeiroId="
                                        + cenario.bruno));
        assertThat(soBruno.get("totais").get("atendimentos").asLong()).isEqualTo(1);
    }

    @Test
    void barbeiroVeSoAPropriaProducao() throws Exception {
        CenarioDaAgenda.BarbeiroLogado caio = cenario.barbeiroLogado("Caio");

        JsonNode propria =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                caio.token(),
                                rota("producao", SEGUNDA, SEGUNDA) + "&barbeiroId=" + cenario.ana));

        assertThat(propria.get("totais").get("atendimentos").asLong()).isZero();
        assertThat(propria.get("porBarbeiro")).isEmpty();
    }

    @Test
    void assinaturasPorPlanoECreditos() throws Exception {
        JsonNode assinaturas = corpo(admin, "assinaturas", "2026-12-01", SEGUNDA);

        assertThat(assinaturas.get("totais").get("vendidas").asLong()).isEqualTo(1);
        assertThat(assinaturas.get("totais").get("ativas").asLong()).isEqualTo(1);
        assertThat(assinaturas.get("totais").get("renovadas").asLong()).isZero();
        assertThat(assinaturas.get("totais").get("receita").asString()).isEqualTo("99.90");
        assertThat(assinaturas.get("porPlano")).hasSize(1);
        JsonNode corte = servico(assinaturas, cenario.corte);
        assertThat(corte.get("usados").asLong()).isEqualTo(1);
        assertThat(corte.get("totalDosCiclos").asLong()).isEqualTo(4);
        assertThat(corte.get("ilimitado").asBoolean()).isFalse();
        assertThat(servico(assinaturas, cenario.barba).get("ilimitado").asBoolean()).isTrue();
        assertThat(assinaturas.get("vencendoNaSemana")).isEmpty();
    }

    @Test
    void vencendoNosProximosSeteDias() throws Exception {
        relogio.avancar(Duration.ofDays(21)); // segunda 28/12; o ciclo vai até 03/01
        entrarDeNovo();

        JsonNode assinaturas = corpo(admin, "assinaturas", "2026-12-01", "2026-12-28");

        assertThat(assinaturas.get("vencendoNaSemana")).hasSize(1);
        assertThat(assinaturas.get("vencendoNaSemana").get(0).get("ultimoDia").asString())
                .isEqualTo("2027-01-03");
    }

    @Test
    void permissoesPorPerfil() throws Exception {
        String barbeiro = cenario.barbeiroLogado("Davi").token();
        String cliente = cenario.cliente().token();

        assertThat(status(atendente, "caixa")).isEqualTo(200);
        assertThat(status(atendente, "producao")).isEqualTo(403);
        assertThat(status(atendente, "assinaturas")).isEqualTo(403);
        assertThat(status(atendente, "producao.csv")).isEqualTo(403);
        assertThat(status(barbeiro, "caixa")).isEqualTo(403);
        assertThat(status(barbeiro, "producao")).isEqualTo(200);
        assertThat(status(barbeiro, "assinaturas")).isEqualTo(403);
        assertThat(status(cliente, "producao")).isEqualTo(403);
        assertThat(status(admin, "assinaturas.csv")).isEqualTo(200);
    }

    @Test
    void periodoValidado() throws Exception {
        MockHttpServletResponse invertido =
                cenario.apoio.get(admin, rota("caixa", SEGUNDA, "2026-12-01"));
        MockHttpServletResponse longo =
                cenario.apoio.get(admin, rota("caixa", "2026-01-01", "2027-01-02"));

        assertThat(invertido.getStatus()).isEqualTo(400);
        assertThat(cenario.apoio.codigo(invertido)).isEqualTo("VALIDACAO");
        assertThat(longo.getStatus()).isEqualTo(400);
        assertThat(cenario.apoio.get(admin, rota("caixa", "2026-01-01", "2026-12-31")).getStatus())
                .isEqualTo(200);
    }

    @Test
    void csvDoCaixaAbreNoExcel() throws Exception {
        MockHttpServletResponse csv =
                cenario.apoio.get(atendente, rota("caixa.csv", SEGUNDA, SEGUNDA));

        assertThat(csv.getStatus()).isEqualTo(200);
        assertThat(csv.getContentType()).startsWith("text/csv");
        assertThat(csv.getHeader("Content-Disposition"))
                .contains("caixa-2026-12-07-a-2026-12-07.csv");
        String texto = csv.getContentAsString(StandardCharsets.UTF_8);
        assertThat(texto)
                .startsWith("﻿Data;Unidade;Forma;Atendimentos;Assinaturas;Total;Gorjeta;")
                .contains(";Pix;40,00;0,00;40,00;5,00;1\r\n")
                .contains("07/12/2026;");
    }

    /** O token vence com o relógio avançado: entra de novo como atendente e ADMIN. */
    private void entrarDeNovo() throws Exception {
        atendente = cenario.equipe("ATENDENTE");
        admin = cenario.equipe("ADMIN");
        cenario.admin = admin;
    }

    private void concluir(long id) throws Exception {
        cenario.patch(
                atendente, "/v1/agendamentos/" + id + "/status", Map.of("status", "CONCLUIDO"));
    }

    private long pagar(long id, String forma, String gorjeta) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("gorjeta", gorjeta);
        MockHttpServletResponse resposta =
                cenario.apoio.enviarComChave(
                        atendente, "/v1/agendamentos/" + id + "/pagamentos", corpo, null);
        assertThat(resposta.getStatus()).as(resposta.getContentAsString()).isEqualTo(201);
        return cenario.apoio.corpo(resposta).get("id").asLong();
    }

    private String rota(String visao, String de, String ate) {
        return "/v1/relatorios/%s?de=%s&ate=%s&unidadeId=%d"
                .formatted(visao, de, ate, cenario.unidade);
    }

    private JsonNode corpo(String token, String visao, String de, String ate) throws Exception {
        MockHttpServletResponse resposta = cenario.apoio.get(token, rota(visao, de, ate));
        assertThat(resposta.getStatus()).isEqualTo(200);
        return cenario.apoio.corpo(resposta);
    }

    private int status(String token, String visao) throws Exception {
        return cenario.apoio.get(token, rota(visao, SEGUNDA, SEGUNDA)).getStatus();
    }

    private static JsonNode barbeiro(JsonNode producao, long id) {
        return producao.get("porBarbeiro")
                .valueStream()
                .filter(b -> b.get("barbeiroId").asLong() == id)
                .findFirst()
                .orElseThrow();
    }

    private static JsonNode servico(JsonNode assinaturas, long id) {
        return assinaturas
                .get("creditos")
                .valueStream()
                .filter(s -> s.get("servicoId").asLong() == id)
                .findFirst()
                .orElseThrow();
    }
}
