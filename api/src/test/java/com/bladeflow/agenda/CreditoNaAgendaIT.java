package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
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
 * Crédito da assinatura na reserva (SPEC 4.4, P38, ADR-0025). Relógio: sexta 04/12/2026 10:00;
 * ciclo 1 de 04/12 a 04/01 (exclusivo). Plano: Corte por ciclo, Barba ilimitada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CreditoNaAgendaIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private AssinaturaDoCenario assinatura;
    private CenarioDaAgenda.Cliente cliente;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 28);
        assinatura = new AssinaturaDoCenario(cenario);
        cliente = cenario.cliente();
    }

    @Test
    void corteDoPlanoConsomeEBarbaIlimitadaNao() throws Exception {
        assinatura.contratar(cliente.id(), 2, 3);

        JsonNode agendado =
                cenario.apoio.corpo(
                        cenario.agendar(
                                cliente.token(),
                                SEGUNDA,
                                "10:00",
                                List.of(cenario.corte, cenario.barba),
                                cenario.ana,
                                null,
                                null));

        assertThat(agendado.get("itens").get(0).get("coberto").asBoolean()).isTrue();
        assertThat(agendado.get("itens").get(1).get("coberto").asBoolean()).isTrue();
        assertThat(agendado.get("valorDevido").asString()).isEqualTo("0.00");
        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
        assertThat(assinatura.usada(cliente.id(), cenario.barba)).isZero();

        JsonNode saldos =
                cenario.apoio
                        .corpo(cenario.apoio.get(cliente.token(), "/v1/me/assinatura"))
                        .get("cicloAtual")
                        .get("saldos");
        assertThat(saldos.get(0).get("reservado").asInt()).isEqualTo(1);
        assertThat(saldos.get(0).get("usado").asInt()).isZero();
        assertThat(saldos.get(0).get("disponivel").asInt()).isEqualTo(1);
        assertThat(saldos.get(1).get("reservado").asInt()).isEqualTo(1);
        assertThat(saldos.get(1).get("disponivel").isNull()).isTrue();
    }

    @Test
    void servicoForaDoPlanoEAvulsoNoMesmoAgendamento() throws Exception {
        long sobrancelha = cenario.apoio.servico(cenario.admin, "Sobrancelha", 15, "20.00");
        cenario.servicos(
                cenario.ana,
                Map.of(cenario.corte, "40.00", cenario.barba, "25.00", sobrancelha, "20.00"));
        assinatura.contratar(cliente.id(), 2, 3);

        JsonNode agendado =
                cenario.apoio.corpo(
                        cenario.agendar(
                                cliente.token(),
                                SEGUNDA,
                                "10:00",
                                List.of(cenario.corte, sobrancelha),
                                cenario.ana,
                                null,
                                null));

        assertThat(agendado.get("itens").get(1).get("coberto").asBoolean()).isFalse();
        assertThat(agendado.get("valorDevido").asString()).isEqualTo("20.00");
        assertThat(agendado.get("total").asString()).isEqualTo("60.00");
    }

    @Test
    void semSaldoRecusaEARecepcaoAgendaComoAvulso() throws Exception {
        assinatura.contratar(cliente.id(), 1, 3);
        cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));

        MockHttpServletResponse semSaldo =
                cenario.agendar(cliente.token(), SEGUNDA, "11:00", cenario.ana);
        assertThat(semSaldo.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(semSaldo)).isEqualTo("SALDO_INSUFICIENTE");

        MockHttpServletResponse peloApp =
                cenario.apoio.post(
                        cliente.token(), "/v1/agendamentos", avulso(SEGUNDA, "11:00", null));
        assertThat(peloApp.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(peloApp)).isEqualTo("AVULSO_SO_NO_PAINEL");

        CenarioDaAgenda.SessaoPainel recepcao = cenario.painel("ATENDENTE");
        JsonNode avulso =
                cenario.apoio.corpo(
                        cenario.postPeloPainel(
                                recepcao,
                                "/v1/agendamentos",
                                avulso(SEGUNDA, "11:00", cliente.id())));
        assertThat(avulso.get("itens").get(0).get("coberto").asBoolean()).isFalse();
        assertThat(avulso.get("valorDevido").asString()).isEqualTo("40.00");
        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
    }

    @Test
    void limiteDeAgendamentosFuturosContaSoOsDaAssinatura() throws Exception {
        assinatura.contratar(cliente.id(), 4, 1);
        CenarioDaAgenda.SessaoPainel recepcao = cenario.painel("ATENDENTE");
        cenario.id(
                cenario.postPeloPainel(
                        recepcao, "/v1/agendamentos", avulso(SEGUNDA, "09:00", cliente.id())));
        cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));

        MockHttpServletResponse noLimite =
                cenario.agendar(cliente.token(), SEGUNDA, "11:00", cenario.ana);

        assertThat(noLimite.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(noLimite)).isEqualTo("LIMITE_AGENDAMENTOS_FUTUROS");
        JsonNode disponibilidade =
                cenario.apoio.corpo(
                        cenario.disponibilidade(
                                cliente.token(), SEGUNDA, List.of(cenario.corte), cenario.ana));
        assertThat(disponibilidade.get("cobertura").get("limiteAtingido").asBoolean()).isTrue();
    }

    @Test
    void dataForaDoCicloEAvulsoEOCicloFuturoCobre() throws Exception {
        long id = assinatura.contratar(cliente.id(), 2, 3);
        String depoisDoCiclo = "2027-01-04";

        JsonNode fora =
                cenario.apoio.corpo(
                        cenario.agendar(cliente.token(), depoisDoCiclo, "10:00", cenario.ana));
        assertThat(fora.get("itens").get(0).get("coberto").asBoolean()).isFalse();

        cenario.apoio.post(
                cenario.admin,
                "/v1/assinaturas/" + id + "/renovacao",
                Map.of("numeroCiclo", 2, "unidadeId", cenario.unidade, "forma", "PIX"));
        JsonNode coberto =
                cenario.apoio.corpo(
                        cenario.agendar(cliente.token(), depoisDoCiclo, "11:00", cenario.ana));
        assertThat(coberto.get("itens").get(0).get("coberto").asBoolean()).isTrue();
    }

    @Test
    void disponibilidadeMostraACoberturaParaOClienteEParaARecepcao() throws Exception {
        assinatura.contratar(cliente.id(), 2, 3);

        JsonNode doApp =
                cenario.apoio
                        .corpo(
                                cenario.disponibilidade(
                                        cliente.token(),
                                        SEGUNDA,
                                        List.of(cenario.corte, cenario.barba),
                                        null))
                        .get("cobertura");
        JsonNode semCliente =
                cenario.apoio
                        .corpo(
                                cenario.disponibilidade(
                                        cenario.admin, SEGUNDA, List.of(cenario.corte), null))
                        .get("cobertura");

        assertThat(doApp.get("servicos").get(0).get("coberto").asBoolean()).isTrue();
        assertThat(doApp.get("servicos").get(0).get("disponivel").asInt()).isEqualTo(2);
        assertThat(doApp.get("servicos").get(1).get("disponivel").isNull()).isTrue();
        assertThat(doApp.get("limiteAtingido").asBoolean()).isFalse();
        assertThat(semCliente.isNull()).isTrue();
    }

    @Test
    void ultimoCreditoDisputadoSoUmLeva() throws Exception {
        assinatura.contratar(cliente.id(), 1, 5);
        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        for (String hora : List.of("09:00", "10:00", "11:00", "13:00")) {
            pedidos.add(() -> cenario.agendar(cliente.token(), SEGUNDA, hora, cenario.ana));
        }

        List<Integer> status = aoMesmoTempo(pedidos);

        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
    }

    private Map<String, Object> avulso(String data, String hora, Long clienteId) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("unidadeId", cenario.unidade);
        corpo.put("servicoIds", List.of(cenario.corte));
        corpo.put("barbeiroId", cenario.ana);
        corpo.put("inicio", data + "T" + hora + ":00-03:00");
        corpo.put("clienteId", clienteId);
        corpo.put("avulso", true);
        return corpo;
    }

    private static List<Integer> aoMesmoTempo(List<Callable<MockHttpServletResponse>> pedidos)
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
