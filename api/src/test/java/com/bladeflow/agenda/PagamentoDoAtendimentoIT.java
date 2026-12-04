package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 * Registro do pagamento do atendimento, desconto, status e pendência "sem pagamento" (SPEC 4.5,
 * P15, P39). Relógio: sexta 04/12 10:00; o atendimento é um Corte com a Ana (R$ 40) na segunda
 * 07/12 10:00–10:30.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class PagamentoDoAtendimentoIT {

    private static final Duration ATE_O_INICIO = Duration.ofDays(3);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private String atendente;
    private CenarioDaAgenda.Cliente cliente;
    private long agendamento;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 31);
        atendente = cenario.equipe("ATENDENTE");
        cliente = cenario.cliente();
        agendamento = cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
    }

    @Test
    void registraPeloValorDevidoComGorjetaEQuita() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();

        MockHttpServletResponse resposta = pagar(atendente, "PIX", "5.00", null);

        assertThat(resposta.getStatus()).isEqualTo(201);
        JsonNode pagamento = cenario.apoio.corpo(resposta);
        assertThat(pagamento.get("valor").asString()).isEqualTo("40.00");
        assertThat(pagamento.get("gorjeta").asString()).isEqualTo("5.00");
        assertThat(pagamento.get("forma").asString()).isEqualTo("PIX");
        assertThat(pagamento.get("unidadeId").asLong()).isEqualTo(cenario.unidade);
        assertThat(pagamento.get("registradoPorNome").asString()).isNotBlank();
        JsonNode detalhe = detalhe();
        assertThat(detalhe.get("quitado").asBoolean()).isTrue();
        assertThat(detalhe.get("pagamento").get("id").asLong())
                .isEqualTo(pagamento.get("id").asLong());
        assertThat(auditorias(pagamento.get("id").asLong(), "PAGAMENTO_REGISTRADO")).isEqualTo(1);
    }

    @Test
    void segundoPagamentoValidoERecusado() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();
        pagar(atendente, "DINHEIRO", null, null);

        MockHttpServletResponse segundo = pagar(atendente, "CARTAO", null, null);

        assertThat(segundo.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(segundo)).isEqualTo("PAGAMENTO_JA_REGISTRADO");
        assertThat(validos()).isEqualTo(1);
    }

    @Test
    void soDepoisDoInicioEForaDeCanceladoEFalta() throws Exception {
        long outro = agendarOutro("11:00");
        MockHttpServletResponse antes = pagar(atendente, "PIX", null, null);
        assertThat(antes.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(antes)).isEqualTo("ANTES_DO_INICIO");

        avancar(ATE_O_INICIO);
        // Depois do início, ainda AGENDADO: aceita (P39).
        assertThat(pagar(atendente, "PIX", null, null).getStatus()).isEqualTo(201);

        avancar(Duration.ofHours(1));
        cenario.patch(
                atendente,
                "/v1/agendamentos/" + outro + "/status",
                Map.of("status", "NAO_COMPARECEU"));
        MockHttpServletResponse falta = pagarEm(outro, atendente, "PIX", null, null);
        assertThat(falta.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(falta)).isEqualTo("STATUS_SEM_PAGAMENTO");
    }

    @Test
    void perfisSemPermissao() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();
        String barbeiro = cenario.barbeiroLogado("Caio").token();

        assertThat(pagar(barbeiro, "PIX", null, null).getStatus()).isEqualTo(403);
        String doCliente = cenario.apoio.token(cliente.telefone());
        assertThat(pagar(doCliente, "PIX", null, null).getStatus()).isEqualTo(403);
        assertThat(
                        cenario.apoio
                                .get(doCliente, "/v1/agendamentos/" + agendamento + "/pagamentos")
                                .getStatus())
                .isEqualTo(403);
        assertThat(validos()).isZero();
    }

    @Test
    void validacaoDaEntrada() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();

        assertThat(pagar(atendente, null, null, null).getStatus()).isEqualTo(400);
        assertThat(pagar(atendente, "PIX", "-1.00", null).getStatus()).isEqualTo(400);
        assertThat(pagar(atendente, "PIX", "1.001", null).getStatus()).isEqualTo(400);
        assertThat(pagar(atendente, "PIX", "abc", null).getStatus()).isEqualTo(400);
        assertThat(pagarEm(999_999_999L, atendente, "PIX", null, null).getStatus()).isEqualTo(404);
        assertThat(validos()).isZero();
    }

    @Test
    void mesmaChaveDevolveOMesmoPagamentoEOutroCorpoERecusado() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();
        String chave = UUID.randomUUID().toString();

        MockHttpServletResponse primeiro = pagar(atendente, "PIX", "2.00", chave);
        MockHttpServletResponse repetido = pagar(atendente, "PIX", "2.00", chave);
        MockHttpServletResponse outroCorpo = pagar(atendente, "DINHEIRO", "2.00", chave);

        assertThat(primeiro.getStatus()).isEqualTo(201);
        assertThat(repetido.getStatus()).isEqualTo(201);
        assertThat(cenario.apoio.corpo(repetido).get("id").asLong())
                .isEqualTo(cenario.apoio.corpo(primeiro).get("id").asLong());
        assertThat(outroCorpo.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(outroCorpo)).isEqualTo("CHAVE_IDEMPOTENCIA_REUTILIZADA");
        assertThat(validos()).isEqualTo(1);
    }

    @Test
    void descontoAntesDoPagamentoReduzOValorDevido() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();

        MockHttpServletResponse demais = desconto("40.01", null);
        MockHttpServletResponse ok = desconto("10.00", "Cliente fiel");
        MockHttpServletResponse repetido = desconto("10.00", "Cliente fiel");

        assertThat(demais.getStatus()).isEqualTo(400);
        assertThat(ok.getStatus()).isEqualTo(204);
        assertThat(repetido.getStatus()).isEqualTo(204);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'agendamento'"
                                        + " AND entidade_id = ? AND acao = 'DESCONTO_ALTERADO'",
                                Integer.class,
                                agendamento))
                .isEqualTo(1);
        assertThat(detalhe().get("valorDevido").asString()).isEqualTo("30.00");
        assertThat(cenario.apoio.corpo(pagar(atendente, "PIX", null, null)).get("valor").asString())
                .isEqualTo("30.00");

        MockHttpServletResponse depois = desconto("5.00", null);
        assertThat(depois.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(depois)).isEqualTo("PAGAMENTO_JA_REGISTRADO");
    }

    @Test
    void descontoTotalNaoGeraPagamento() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();
        desconto("40.00", "Cortesia");

        MockHttpServletResponse resposta = pagar(atendente, "PIX", null, null);

        assertThat(resposta.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(resposta)).isEqualTo("SEM_VALOR_DEVIDO");
        assertThat(detalhe().get("quitado").asBoolean()).isTrue();
    }

    @Test
    void atendimentoCobertoPelaAssinaturaNaoTemPagamento() throws Exception {
        CenarioDaAgenda.Cliente assinante = cenario.cliente();
        new AssinaturaDoCenario(cenario).contratar(assinante.id(), 2, 2);
        long coberto =
                cenario.id(
                        cenario.agendar(
                                assinante.token(),
                                SEGUNDA,
                                "14:00",
                                List.of(cenario.corte, cenario.barba),
                                cenario.ana,
                                null,
                                null));
        avancar(ATE_O_INICIO.plusHours(5));

        MockHttpServletResponse resposta = pagarEm(coberto, atendente, "PIX", "5.00", null);

        assertThat(resposta.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(resposta)).isEqualTo("SEM_VALOR_DEVIDO");
    }

    @Test
    void atendimentoPagoNaoViraCanceladoNemFalta() throws Exception {
        avancar(ATE_O_INICIO.plusHours(2));
        // Depois do fim, o job marcaria NAO_ATUALIZADO; aqui a recepção paga ainda em AGENDADO.
        pagar(atendente, "PIX", null, null);

        MockHttpServletResponse falta =
                cenario.patch(
                        atendente,
                        "/v1/agendamentos/" + agendamento + "/status",
                        Map.of("status", "NAO_COMPARECEU"));
        MockHttpServletResponse cancelado =
                cenario.apoio.post(
                        atendente,
                        "/v1/agendamentos/" + agendamento + "/cancelamento",
                        Map.of("motivo", "BARBEARIA"));

        assertThat(falta.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(falta)).isEqualTo("PAGAMENTO_VALIDO");
        assertThat(cancelado.getStatus()).isEqualTo(409);
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");
        assertThat(concluir().getStatus()).isEqualTo(200);
    }

    @Test
    void pendenciaSemPagamentoSomaOAReceberEFiltraPorUnidade() throws Exception {
        long outro = agendarOutro("11:00");
        avancar(ATE_O_INICIO.plusHours(2));
        concluir();
        cenario.patch(
                atendente, "/v1/agendamentos/" + outro + "/status", Map.of("status", "CONCLUIDO"));

        JsonNode antes = pendencias();
        assertThat(antes.get("aReceber").asString()).isEqualTo("80.00");
        assertThat(ids(antes)).containsExactly(agendamento, outro);

        pagar(atendente, "PIX", null, null);
        JsonNode depois = pendencias();
        assertThat(depois.get("aReceber").asString()).isEqualTo("40.00");
        assertThat(ids(depois)).containsExactly(outro);

        long outraUnidade = cenario.apoio.unidade(cenario.admin, "Outra " + UUID.randomUUID());
        JsonNode filtrado =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente,
                                "/v1/pendencias/sem-pagamento?unidadeId=" + outraUnidade));
        assertThat(filtrado.get("agendamentos").size()).isZero();
        assertThat(
                        cenario.apoio
                                .get(
                                        cenario.barbeiroLogado("Davi").token(),
                                        "/v1/pendencias/sem-pagamento")
                                .getStatus())
                .isEqualTo(403);
    }

    /** Regressão (revisão do PR #16): cliente e barbeiro não veem forma, valor nem gorjeta. */
    @Test
    void clienteEBarbeiroNaoVeemOsDetalhesDoPagamento() throws Exception {
        CenarioDaAgenda.BarbeiroLogado barbeiro = cenario.barbeiroLogado("Caio");
        long doCaio =
                cenario.id(
                        cenario.agendar(
                                cliente.token(),
                                SEGUNDA,
                                "15:00",
                                List.of(cenario.corte),
                                barbeiro.id(),
                                null,
                                null));
        // Pagamento gravado direto: o relógio não anda e os tokens continuam válidos.
        jdbc.update(
                """
                INSERT INTO pagamento (unidade_id, agendamento_id, valor, gorjeta, forma,
                                       registrado_por, registrado_em)
                SELECT unidade_id, id, 45.00, 5.00, 'PIX', criado_por, now()
                FROM agendamento WHERE id = ?
                """,
                doCaio);

        JsonNode doCliente =
                cenario.apoio.corpo(
                        cenario.apoio.get(cliente.token(), "/v1/me/agendamentos/" + doCaio));
        JsonNode daAgenda =
                cenario.apoio.corpo(
                        cenario.apoio.get(barbeiro.token(), "/v1/agendamentos/" + doCaio));
        JsonNode daRecepcao =
                cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/agendamentos/" + doCaio));

        assertThat(doCliente.get("pagamento").isNull()).isTrue();
        assertThat(doCliente.get("quitado").asBoolean()).isTrue();
        assertThat(daAgenda.get("pagamento").isNull()).isTrue();
        assertThat(daRecepcao.get("pagamento").get("forma").asString()).isEqualTo("PIX");
    }

    // ---------------------------------------------------------------------------------------

    /** O token vence em 15 min de relógio: renova as sessões da equipe ao avançar. */
    private void avancar(Duration quanto) throws Exception {
        relogio.avancar(quanto);
        atendente = cenario.equipe("ATENDENTE");
        cenario.admin = cenario.equipe("ADMIN");
    }

    private JsonNode pendencias() throws Exception {
        return cenario.apoio.corpo(
                cenario.apoio.get(
                        atendente, "/v1/pendencias/sem-pagamento?unidadeId=" + cenario.unidade));
    }

    private static List<Long> ids(JsonNode pendencias) {
        return pendencias.get("agendamentos").valueStream().map(a -> a.get("id").asLong()).toList();
    }

    private long agendarOutro(String hora) throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        return cenario.id(cenario.agendar(outro.token(), SEGUNDA, hora, cenario.ana));
    }

    private MockHttpServletResponse concluir() throws Exception {
        return cenario.patch(
                atendente,
                "/v1/agendamentos/" + agendamento + "/status",
                Map.of("status", "CONCLUIDO"));
    }

    private MockHttpServletResponse pagar(String token, String forma, String gorjeta, String chave)
            throws Exception {
        return pagarEm(agendamento, token, forma, gorjeta, chave);
    }

    private MockHttpServletResponse pagarEm(
            long id, String token, String forma, String gorjeta, String chave) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("gorjeta", gorjeta);
        return cenario.apoio.enviarComChave(
                token, "/v1/agendamentos/" + id + "/pagamentos", corpo, chave);
    }

    private MockHttpServletResponse desconto(String valor, String motivo) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("desconto", valor);
        corpo.put("motivoDesconto", motivo);
        return cenario.apoio.put(atendente, "/v1/agendamentos/" + agendamento + "/desconto", corpo);
    }

    private JsonNode detalhe() throws Exception {
        return cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/agendamentos/" + agendamento));
    }

    private int validos() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM pagamento WHERE agendamento_id = ? AND anulado_em IS NULL",
                Integer.class,
                agendamento);
    }

    private int auditorias(long pagamento, String acao) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM auditoria WHERE entidade = 'pagamento' AND entidade_id = ?"
                        + " AND acao = ?",
                Integer.class,
                pagamento,
                acao);
    }
}
