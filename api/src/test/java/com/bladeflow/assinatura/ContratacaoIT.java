package com.bladeflow.assinatura;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.ArrayList;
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

/** Contratação só pelo ADMIN, com o pagamento do ciclo (SPEC 4.4, 4.6, P07, P29, P37). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class ContratacaoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAssinatura cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAssinatura(mvc, json, jdbc, senhas, 25);
    }

    @Test
    void contrataComCicloSaldosEPagamento() throws Exception {
        CenarioDaAssinatura.Cliente cliente = cenario.cliente();

        MockHttpServletResponse resposta = cenario.contratar(cenario.admin, cliente.id(), null);

        assertThat(resposta.getStatus()).isEqualTo(201);
        JsonNode assinatura = cenario.apoio.corpo(resposta);
        assertThat(assinatura.get("status").asString()).isEqualTo("ATIVA");
        assertThat(assinatura.get("situacao").asString()).isEqualTo("A_VENCER");
        assertThat(assinatura.get("dataBase").asString()).isEqualTo("2026-12-04");
        assertThat(assinatura.get("validoAte").asString()).isEqualTo("2027-01-03");
        JsonNode ciclo = assinatura.get("cicloAtual");
        assertThat(ciclo.get("numero").asInt()).isEqualTo(1);
        assertThat(ciclo.get("fim").asString()).isEqualTo("2027-01-04");
        assertThat(ciclo.get("precoPago").asString()).isEqualTo("99.90");
        assertThat(ciclo.get("saldos").get(0).get("total").asInt()).isEqualTo(4);
        assertThat(ciclo.get("saldos").get(1).get("total").isNull()).isTrue();
        assertThat(
                        jdbc.queryForMap(
                                "SELECT valor::text AS valor, forma FROM pagamento"
                                        + " WHERE ciclo_assinatura_id = ?",
                                ciclo.get("id").asLong()))
                .containsEntry("valor", "99.90")
                .containsEntry("forma", "PIX");
    }

    @Test
    void soOAdminContrataEOClienteTemUmaAtiva() throws Exception {
        CenarioDaAssinatura.Cliente cliente = cenario.cliente();
        String atendente = cenario.apoio.entrarComo("ATENDENTE");

        assertThat(cenario.contratar(atendente, cliente.id(), null).getStatus()).isEqualTo(403);
        cenario.id(cenario.contratar(cenario.admin, cliente.id(), null));
        MockHttpServletResponse segunda = cenario.contratar(cenario.admin, cliente.id(), null);

        assertThat(segunda.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(segunda)).isEqualTo("ASSINATURA_ATIVA_EXISTENTE");
    }

    @Test
    void vencidaEEncerradaNaHoraSemEsperarOJob() throws Exception {
        CenarioDaAssinatura.Cliente cliente = cenario.cliente();
        long primeira = cenario.id(cenario.contratar(cenario.admin, cliente.id(), null));
        relogio.avancar(Duration.ofDays(31));
        cenario.entrarDeNovo();

        long segunda = cenario.id(cenario.contratar(cenario.admin, cliente.id(), null));

        assertThat(segunda).isNotEqualTo(primeira);
        assertThat(cenario.status(primeira)).isEqualTo("EXPIRADA");
        assertThat(cenario.status(segunda)).isEqualTo("ATIVA");
    }

    @Test
    void planoInativoNaoContrata() throws Exception {
        cenario.apoio.post(cenario.admin, "/v1/planos/" + cenario.plano + "/inativacao", null);

        MockHttpServletResponse resposta =
                cenario.contratar(cenario.admin, cenario.cliente().id(), null);

        assertThat(resposta.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(resposta)).isEqualTo("PLANO_INDISPONIVEL");
    }

    @Test
    void mesmaChaveDevolveAMesmaEOutroCorpoERecusado() throws Exception {
        CenarioDaAssinatura.Cliente cliente = cenario.cliente();
        String chave = UUID.randomUUID().toString();

        long primeira = cenario.id(cenario.contratar(cenario.admin, cliente.id(), chave));
        long repetida = cenario.id(cenario.contratar(cenario.admin, cliente.id(), chave));
        MockHttpServletResponse outroCorpo =
                cenario.contratar(cenario.admin, cenario.cliente().id(), chave);

        assertThat(repetida).isEqualTo(primeira);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM assinatura WHERE cliente_id = ?",
                                Integer.class,
                                cliente.id()))
                .isEqualTo(1);
        assertThat(outroCorpo.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(outroCorpo)).isEqualTo("CHAVE_IDEMPOTENCIA_REUTILIZADA");
    }

    @Test
    void duasContratacoesAoMesmoTempoSoUmaPassa() throws Exception {
        CenarioDaAssinatura.Cliente cliente = cenario.cliente();
        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pedidos.add(() -> cenario.contratar(cenario.admin, cliente.id(), null));
        }

        List<Integer> status = aoMesmoTempo(pedidos);

        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM pagamento p JOIN ciclo_assinatura c"
                                        + " ON c.id = p.ciclo_assinatura_id JOIN assinatura a"
                                        + " ON a.id = c.assinatura_id WHERE a.cliente_id = ?",
                                Integer.class,
                                cliente.id()))
                .isEqualTo(1);
    }

    @Test
    void validacaoDoPedido() throws Exception {
        MockHttpServletResponse semForma =
                cenario.apoio.post(
                        cenario.admin,
                        "/v1/assinaturas",
                        Map.of(
                                "clienteId",
                                cenario.cliente().id(),
                                "planoId",
                                cenario.plano,
                                "unidadeId",
                                cenario.unidade));

        assertThat(semForma.getStatus()).isEqualTo(400);
    }

    static List<Integer> aoMesmoTempo(List<Callable<MockHttpServletResponse>> pedidos)
            throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> respostas = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(pedidos.size())) {
            for (Callable<MockHttpServletResponse> pedido : pedidos) {
                respostas.add(
                        executor.submit(() -> {
                            largada.await();
                            return pedido.call();
                        }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<MockHttpServletResponse> resposta : respostas) {
                status.add(resposta.get(60, TimeUnit.SECONDS).getStatus());
            }
            return status;
        }
    }
}
