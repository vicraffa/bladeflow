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
 * Correção com motivo (P28), anulação sem apagar, pagamento do ciclo (P39) e concorrência do
 * registro (SPEC 4.5, ADR-0012). O atendimento é um Corte com a Ana (R$ 40) na segunda 07/12 10:00,
 * concluído antes de cada teste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CorrecaoEAnulacaoDePagamentoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private String atendente;
    private long agendamento;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 32);
        atendente = cenario.equipe("ATENDENTE");
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        agendamento = cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
        avancar(Duration.ofDays(3));
        cenario.patch(
                atendente,
                "/v1/agendamentos/" + agendamento + "/status",
                Map.of("status", "CONCLUIDO"));
    }

    @Test
    void correcaoExigeMotivoEAuditaAntesDepoisEAutor() throws Exception {
        long pagamento = pagar("PIX", "0.00");

        MockHttpServletResponse semMotivo = corrigir(pagamento, Map.of("forma", "DINHEIRO"));
        MockHttpServletResponse curto =
                corrigir(pagamento, Map.of("forma", "DINHEIRO", "motivo", "ok"));
        assertThat(semMotivo.getStatus()).isEqualTo(400);
        assertThat(curto.getStatus()).isEqualTo(400);

        MockHttpServletResponse corrigido =
                corrigir(
                        pagamento,
                        Map.of("forma", "DINHEIRO", "gorjeta", "3.00", "motivo", "Forma errada"));

        assertThat(corrigido.getStatus()).isEqualTo(200);
        JsonNode corpo = cenario.apoio.corpo(corrigido);
        assertThat(corpo.get("forma").asString()).isEqualTo("DINHEIRO");
        assertThat(corpo.get("gorjeta").asString()).isEqualTo("3.00");
        JsonNode correcao = corpo.get("correcoes").get(0);
        assertThat(correcao.get("motivo").asString()).isEqualTo("Forma errada");
        assertThat(correcao.get("usuarioNome").asString()).isNotBlank();
        assertThat(correcao.get("antes").get("forma").asString()).isEqualTo("PIX");
        assertThat(correcao.get("depois").get("forma").asString()).isEqualTo("DINHEIRO");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT usuario_id IS NOT NULL FROM auditoria WHERE entidade = 'pagamento'"
                                        + " AND entidade_id = ? AND acao = 'PAGAMENTO_CORRIGIDO'",
                                Boolean.class,
                                pagamento))
                .isTrue();
    }

    @Test
    void correcaoDoDescontoRecalculaOValorESemMudancaNaoAudita() throws Exception {
        long pagamento = pagar("PIX", null);

        MockHttpServletResponse demais =
                corrigir(pagamento, Map.of("desconto", "40.00", "motivo", "Desconto total"));
        assertThat(demais.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(demais)).isEqualTo("SEM_VALOR_DEVIDO");

        MockHttpServletResponse corrigido =
                corrigir(
                        pagamento,
                        Map.of(
                                "desconto",
                                "15.00",
                                "motivoDesconto",
                                "Promoção",
                                "motivo",
                                "Esqueceu o desconto"));
        assertThat(cenario.apoio.corpo(corrigido).get("valor").asString()).isEqualTo("25.00");
        JsonNode detalhe =
                cenario.apoio.corpo(
                        cenario.apoio.get(atendente, "/v1/agendamentos/" + agendamento));
        assertThat(detalhe.get("desconto").asString()).isEqualTo("15.00");
        assertThat(detalhe.get("valorDevido").asString()).isEqualTo("25.00");

        corrigir(pagamento, Map.of("desconto", "15.00", "forma", "PIX", "motivo", "Nada muda"));
        assertThat(correcoes(pagamento)).isEqualTo(1);
    }

    @Test
    void anulacaoNaoApagaRepetirNaoTemEfeitoELiberaNovoRegistro() throws Exception {
        long pagamento = pagar("CARTAO", null);

        MockHttpServletResponse semMotivo = anular(pagamento, null);
        MockHttpServletResponse anulado = anular(pagamento, "Lançado no atendimento errado");
        MockHttpServletResponse repetido = anular(pagamento, "Lançado no atendimento errado");

        assertThat(semMotivo.getStatus()).isEqualTo(400);
        assertThat(anulado.getStatus()).isEqualTo(200);
        assertThat(cenario.apoio.corpo(anulado).get("anuladoEm").isNull()).isFalse();
        assertThat(repetido.getStatus()).isEqualTo(200);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'pagamento'"
                                        + " AND entidade_id = ? AND acao = 'PAGAMENTO_ANULADO'",
                                Integer.class,
                                pagamento))
                .isEqualTo(1);

        MockHttpServletResponse corrigir =
                corrigir(pagamento, Map.of("forma", "PIX", "motivo", "Depois de anular"));
        assertThat(corrigir.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(corrigir)).isEqualTo("PAGAMENTO_ANULADO");

        long novo = pagar("PIX", null);
        JsonNode historico =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente, "/v1/agendamentos/" + agendamento + "/pagamentos"));
        assertThat(historico.size()).isEqualTo(2);
        assertThat(historico.get(0).get("motivoAnulacao").asString())
                .isEqualTo("Lançado no atendimento errado");
        assertThat(historico.get(1).get("id").asLong()).isEqualTo(novo);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM pagamento WHERE agendamento_id = ?",
                                Integer.class,
                                agendamento))
                .isEqualTo(2);
    }

    @Test
    void pagamentoDoCicloSoOAdminCorrigeENaoSeAnula() throws Exception {
        CenarioDaAgenda.Cliente assinante = cenario.cliente();
        new AssinaturaDoCenario(cenario).contratar(assinante.id(), 2, 2);
        long doCiclo =
                jdbc.queryForObject(
                        """
                        SELECT p.id FROM pagamento p
                        JOIN ciclo_assinatura c ON c.id = p.ciclo_assinatura_id
                        JOIN assinatura a ON a.id = c.assinatura_id
                        WHERE a.cliente_id = ?
                        """,
                        Long.class,
                        assinante.id());

        assertThat(
                        corrigir(
                                        doCiclo,
                                        Map.of("forma", "DINHEIRO", "motivo", "Pagou em dinheiro"))
                                .getStatus())
                .isEqualTo(403);
        MockHttpServletResponse peloAdmin =
                cenario.patch(
                        cenario.admin,
                        "/v1/pagamentos/" + doCiclo,
                        Map.of("forma", "DINHEIRO", "motivo", "Pagou em dinheiro"));
        assertThat(peloAdmin.getStatus()).isEqualTo(200);
        assertThat(cenario.apoio.corpo(peloAdmin).get("forma").asString()).isEqualTo("DINHEIRO");
        assertThat(
                        cenario.patch(
                                        cenario.admin,
                                        "/v1/pagamentos/" + doCiclo,
                                        Map.of("desconto", "1.00", "motivo", "Desconto no ciclo"))
                                .getStatus())
                .isEqualTo(400);

        MockHttpServletResponse anular =
                cenario.apoio.post(
                        cenario.admin,
                        "/v1/pagamentos/" + doCiclo + "/anulacao",
                        Map.of("motivo", "Teste de anulação"));
        assertThat(anular.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(anular)).isEqualTo("ANULACAO_DE_CICLO_INDISPONIVEL");
    }

    @Test
    void doisRegistrosAoMesmoTempoSoUmPassa() throws Exception {
        String outra = cenario.equipe("ATENDENTE");
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> resultados = new ArrayList<>();
            for (String token : List.of(atendente, outra)) {
                Callable<Integer> tarefa =
                        () -> {
                            largada.await();
                            return pagarComo(token, "PIX").getStatus();
                        };
                resultados.add(executor.submit(tarefa));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<Integer> resultado : resultados) {
                status.add(resultado.get(30, TimeUnit.SECONDS));
            }
            assertThat(status).containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdownNow();
        }
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM pagamento WHERE agendamento_id = ?"
                                        + " AND anulado_em IS NULL",
                                Integer.class,
                                agendamento))
                .isEqualTo(1);
    }

    /** Revisão do PR #16, achado 1: na correção, valor fora do limite é 400, nunca 500. */
    @Test
    void correcaoComValorForaDoLimiteEValidacao() throws Exception {
        long pagamento = pagar("PIX", null);

        MockHttpServletResponse[] respostas = new MockHttpServletResponse[2];
        assertTimeoutPreemptively(
                Duration.ofSeconds(20),
                () -> {
                    respostas[0] =
                            corrigir(
                                    pagamento,
                                    Map.of("gorjeta", "100000000.00", "motivo", "Gorjeta"));
                    respostas[1] =
                            corrigir(
                                    pagamento, Map.of("desconto", "1e999999999", "motivo", "Desc"));
                });

        assertThat(respostas[0].getStatus()).isEqualTo(400);
        assertThat(respostas[1].getStatus()).isEqualTo(400);
        assertThat(correcoes(pagamento)).isZero();
    }

    /**
     * Revisão do PR #16, achado 2: mudar só o motivo do desconto não pode auditar antes == depois.
     */
    @Test
    void correcaoDoMotivoDoDescontoFicaVisivelNaAuditoria() throws Exception {
        long pagamento = pagar("PIX", null);
        corrigir(
                pagamento,
                Map.of("desconto", "10.00", "motivoDesconto", "Promoção", "motivo", "Desconto"));

        MockHttpServletResponse resposta =
                corrigir(pagamento, Map.of("motivoDesconto", "Cliente fiel", "motivo", "Texto"));

        assertThat(resposta.getStatus()).isEqualTo(200);
        JsonNode ultima = cenario.apoio.corpo(resposta).get("correcoes").get(1);
        assertThat(ultima.get("antes")).isNotEqualTo(ultima.get("depois"));
        // O texto antigo não se perde (decisão A da revisão do PR #16).
        assertThat(ultima.get("antes").get("motivoDesconto").asString()).isEqualTo("Promoção");
        assertThat(ultima.get("depois").get("motivoDesconto").asString()).isEqualTo("Cliente fiel");
    }

    /** Revisão do PR #16, achado 4: desconto zerado na correção não guarda motivo de desconto. */
    @Test
    void descontoZeradoNaCorrecaoLimpaOMotivo() throws Exception {
        long pagamento = pagar("PIX", null);
        corrigir(
                pagamento,
                Map.of("desconto", "10.00", "motivoDesconto", "Promoção", "motivo", "Desconto"));

        corrigir(pagamento, Map.of("desconto", "0.00", "motivo", "Sem desconto afinal"));

        assertThat(
                        jdbc.queryForObject(
                                "SELECT motivo_desconto FROM agendamento WHERE id = ?",
                                String.class,
                                agendamento))
                .isNull();
    }

    // ---------------------------------------------------------------------------------------

    /** O token vence em 15 min de relógio: renova as sessões da equipe ao avançar. */
    private void avancar(Duration quanto) throws Exception {
        relogio.avancar(quanto);
        atendente = cenario.equipe("ATENDENTE");
        cenario.admin = cenario.equipe("ADMIN");
    }

    private long pagar(String forma, String gorjeta) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("forma", forma);
        corpo.put("gorjeta", gorjeta);
        MockHttpServletResponse resposta =
                cenario.apoio.post(
                        atendente, "/v1/agendamentos/" + agendamento + "/pagamentos", corpo);
        assertThat(resposta.getStatus()).as(resposta.getContentAsString()).isEqualTo(201);
        return cenario.apoio.corpo(resposta).get("id").asLong();
    }

    private MockHttpServletResponse pagarComo(String token, String forma) throws Exception {
        return cenario.apoio.post(
                token, "/v1/agendamentos/" + agendamento + "/pagamentos", Map.of("forma", forma));
    }

    private MockHttpServletResponse corrigir(long pagamento, Map<String, Object> corpo)
            throws Exception {
        return cenario.patch(atendente, "/v1/pagamentos/" + pagamento, corpo);
    }

    private MockHttpServletResponse anular(long pagamento, String motivo) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("motivo", motivo);
        return cenario.apoio.post(atendente, "/v1/pagamentos/" + pagamento + "/anulacao", corpo);
    }

    private int correcoes(long pagamento) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM auditoria WHERE entidade = 'pagamento'"
                        + " AND entidade_id = ? AND acao = 'PAGAMENTO_CORRIGIDO'",
                Integer.class,
                pagamento);
    }
}
