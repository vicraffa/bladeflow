package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
        // Desconto total: só o ADMIN (revisão do PR #16, P39).
        MockHttpServletResponse pelaAtendente = desconto("40.00", "Cortesia");
        assertThat(pelaAtendente.getStatus()).isEqualTo(403);
        assertThat(cenario.apoio.corpo(pelaAtendente).get("codigo").asString())
                .isEqualTo("SEM_PERMISSAO");
        MockHttpServletResponse peloAdmin =
                cenario.apoio.put(
                        cenario.admin,
                        "/v1/agendamentos/" + agendamento + "/desconto",
                        Map.of("desconto", "40.00", "motivoDesconto", "Cortesia"));
        assertThat(peloAdmin.getStatus()).isEqualTo(204);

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

        // Paginada; o "a receber" soma todas as páginas (revisão do PR #16).
        JsonNode primeiraPagina =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente,
                                "/v1/pendencias/sem-pagamento?tamanho=1&unidadeId="
                                        + cenario.unidade));
        assertThat(ids(primeiraPagina)).containsExactly(agendamento);
        assertThat(primeiraPagina.get("agendamentos").get("total").asLong()).isEqualTo(2);
        assertThat(primeiraPagina.get("aReceber").asString()).isEqualTo("80.00");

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
        assertThat(filtrado.get("agendamentos").get("total").asLong()).isZero();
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

    /** Revisão do PR #16, achado 1: valor acima de NUMERIC(10,2) é 400, nunca 500 nem travar. */
    @Test
    void gorjetaEDescontoForaDoLimiteSaoValidacao() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();

        MockHttpServletResponse[] respostas = new MockHttpServletResponse[3];
        assertTimeoutPreemptively(
                Duration.ofSeconds(20),
                () -> {
                    respostas[0] = pagar(atendente, "PIX", "100000000.00", null);
                    respostas[1] =
                            pagar(atendente, "PIX", "1e999999999", UUID.randomUUID().toString());
                    respostas[2] = desconto("1e999999999", null);
                });

        assertThat(respostas[0].getStatus()).isEqualTo(400);
        assertThat(respostas[1].getStatus()).isEqualTo(400);
        assertThat(respostas[2].getStatus()).isEqualTo(400);
        assertThat(validos()).isZero();
        assertThat(pagar(atendente, "PIX", "99999999.99", null).getStatus()).isEqualTo(201);
    }

    /** Revisão do PR #16, achado 3: "5" e "5.00" (e ausente e "0") são o mesmo pedido. */
    @Test
    void mesmaChaveComGorjetaEscritaDeOutroJeitoDevolveOMesmoPagamento() throws Exception {
        avancar(ATE_O_INICIO);
        concluir();
        String chave = UUID.randomUUID().toString();

        MockHttpServletResponse primeiro = pagar(atendente, "PIX", "5", chave);
        MockHttpServletResponse repetido = pagar(atendente, "PIX", "5.00", chave);

        assertThat(repetido.getStatus()).as(repetido.getContentAsString()).isEqualTo(201);
        assertThat(cenario.apoio.corpo(repetido).get("id").asLong())
                .isEqualTo(cenario.apoio.corpo(primeiro).get("id").asLong());

        long outro = agendarOutroJaComecado();
        String outraChave = UUID.randomUUID().toString();
        MockHttpServletResponse semGorjeta = pagarEm(outro, atendente, "PIX", null, outraChave);
        MockHttpServletResponse comZero = pagarEm(outro, atendente, "PIX", "0", outraChave);
        assertThat(comZero.getStatus()).as(comZero.getContentAsString()).isEqualTo(201);
        assertThat(cenario.apoio.corpo(comZero).get("id").asLong())
                .isEqualTo(cenario.apoio.corpo(semGorjeta).get("id").asLong());
    }

    /**
     * Revisão do PR #16, achado 5: pagamento e cancelamento (ou falta) ao mesmo tempo. Nunca 500 e
     * nunca pagamento válido em atendimento cancelado ou com falta.
     */
    @Test
    void pagamentoDisputadoComCancelamentoEFalta() throws Exception {
        List<Long> agendamentos = new ArrayList<>(List.of(agendamento));
        for (String hora : List.of("11:00", "13:00", "14:00", "15:00", "16:00")) {
            agendamentos.add(agendarOutro(hora));
        }
        avancar(ATE_O_INICIO.plusHours(7));
        String outra = cenario.equipe("ATENDENTE");

        for (int i = 0; i < agendamentos.size(); i++) {
            long id = agendamentos.get(i);
            boolean cancelar = i % 2 == 0;
            Callable<MockHttpServletResponse> pagamento =
                    () -> pagarEm(id, atendente, "PIX", null, null);
            Callable<MockHttpServletResponse> mudanca =
                    cancelar
                            ? () ->
                                    cenario.apoio.post(
                                            outra,
                                            "/v1/agendamentos/" + id + "/cancelamento",
                                            Map.of("motivo", "CLIENTE"))
                            : () ->
                                    cenario.patch(
                                            outra,
                                            "/v1/agendamentos/" + id + "/status",
                                            Map.of("status", "NAO_COMPARECEU"));
            List<Integer> status = disputar(pagamento, mudanca);

            // Ou o pagamento vence (a mudança leva 409), ou a mudança vence (o pagamento, 422).
            assertThat(status).isIn(List.of(201, 409), List.of(422, 200));
        }
        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT count(*) FROM agendamento a
                                WHERE a.status IN ('CANCELADO', 'NAO_COMPARECEU')
                                  AND EXISTS (SELECT 1 FROM pagamento p
                                              WHERE p.agendamento_id = a.id AND p.anulado_em IS NULL)
                                """,
                                Integer.class))
                .isZero();
    }

    // ---------------------------------------------------------------------------------------

    private List<Integer> disputar(
            Callable<MockHttpServletResponse> primeira, Callable<MockHttpServletResponse> segunda)
            throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
            for (Callable<MockHttpServletResponse> tarefa : List.of(primeira, segunda)) {
                futuros.add(
                        executor.submit(() -> {
                            largada.await();
                            return tarefa.call();
                        }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<MockHttpServletResponse> futuro : futuros) {
                status.add(futuro.get(30, TimeUnit.SECONDS).getStatus());
            }
            return status;
        } finally {
            executor.shutdownNow();
        }
    }

    /** Agendamento de outro cliente às 11:00 de segunda, com o relógio já depois do início. */
    private long agendarOutroJaComecado() throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO agendamento (unidade_id, cliente_id, barbeiro_id, inicio, fim,
                                                 status, criado_por, origem, criado_em)
                        SELECT unidade_id, ?, barbeiro_id, inicio + interval '1 hour',
                               fim + interval '1 hour', 'CONCLUIDO', criado_por, 'APP', now()
                        FROM agendamento WHERE id = ? RETURNING id
                        """,
                        Long.class,
                        outro.id(),
                        agendamento);
        jdbc.update(
                """
                INSERT INTO agendamento_item (agendamento_id, servico_id, preco_snapshot,
                                              duracao_snapshot)
                SELECT ?, servico_id, preco_snapshot, duracao_snapshot
                FROM agendamento_item WHERE agendamento_id = ?
                """,
                id,
                agendamento);
        return id;
    }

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
        return pendencias
                .get("agendamentos")
                .get("itens")
                .valueStream()
                .map(a -> a.get("id").asLong())
                .toList();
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
