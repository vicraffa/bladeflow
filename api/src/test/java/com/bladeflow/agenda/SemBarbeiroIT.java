package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.ArrayList;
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
 * Pendência "sem barbeiro" e a corrida da redistribuição com uma reserva (SPEC 4.1, P36, ADR-0023).
 * O agendamento de Corte + Barba da Ana fica sem barbeiro quando ela é inativada, porque o Bruno
 * não faz Barba.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class SemBarbeiroIT {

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
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 22);
        atendente = cenario.equipe("ATENDENTE");
        agendamento =
                cenario.id(
                        cenario.agendar(
                                cenario.cliente().token(),
                                SEGUNDA,
                                "10:00",
                                List.of(cenario.corte, cenario.barba),
                                cenario.ana,
                                null,
                                null));
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.ana + "/inativacao?idsPrevia=" + agendamento,
                Map.of());
    }

    @Test
    void listaComOBarbeiroAnteriorEOMotivo() throws Exception {
        JsonNode lista =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente,
                                "/v1/pendencias/sem-barbeiro?unidadeId=" + cenario.unidade));

        assertThat(lista.size()).isEqualTo(1);
        JsonNode pendencia = lista.get(0);
        assertThat(pendencia.get("agendamento").get("id").asLong()).isEqualTo(agendamento);
        assertThat(pendencia.get("agendamento").get("barbeiroId").isNull()).isTrue();
        assertThat(pendencia.get("barbeiroAnteriorNome").asString()).isEqualTo("Ana");
        assertThat(pendencia.get("motivo").asString()).isEqualTo("INATIVACAO");
    }

    @Test
    void atribuiSoQuemFazOsServicosEMantemOPreco() throws Exception {
        JsonNode opcoes = cenario.apoio.corpo(cenario.apoio.get(atendente, rota() + "/barbeiros"));
        assertThat(opcoes.get("livres").size()).isZero();
        assertThat(opcoes.get("foraDaLista").get(0).get("porque").asString())
                .isEqualTo("NAO_FAZ_O_SERVICO");

        MockHttpServletResponse naoFaz = atribuir(atendente, cenario.bruno);
        assertThat(naoFaz.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(naoFaz)).isEqualTo("BARBEIRO_INDISPONIVEL");

        cenario.servicos(cenario.bruno, Map.of(cenario.corte, "50.00", cenario.barba, "30.00"));
        MockHttpServletResponse atribuido = atribuir(atendente, cenario.bruno);
        MockHttpServletResponse repetido = atribuir(atendente, cenario.bruno);

        assertThat(atribuido.getStatus()).isEqualTo(200);
        assertThat(cenario.apoio.corpo(atribuido).get("barbeiroId").asLong())
                .isEqualTo(cenario.bruno);
        assertThat(cenario.apoio.corpo(atribuido).get("total").asString()).isEqualTo("65.00");
        assertThat(repetido.getStatus()).isEqualTo(200);
        assertThat(cenario.auditorias(agendamento, "AGENDAMENTO_ATRIBUIDO")).isEqualTo(1);
    }

    @Test
    void barbeiroOcupadoDa409() throws Exception {
        cenario.servicos(cenario.bruno, Map.of(cenario.corte, "50.00", cenario.barba, "30.00"));
        cenario.id(cenario.agendar(cenario.cliente().token(), SEGUNDA, "10:00", cenario.bruno));

        MockHttpServletResponse ocupado = atribuir(atendente, cenario.bruno);

        assertThat(ocupado.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(ocupado)).isEqualTo("HORARIO_INDISPONIVEL");
    }

    @Test
    void soARecepcaoVeEAtribui() throws Exception {
        String barbeiro = cenario.barbeiroLogado("Caio").token();
        String cliente = cenario.cliente().token();

        assertThat(cenario.apoio.get(barbeiro, "/v1/pendencias/sem-barbeiro").getStatus())
                .isEqualTo(403);
        assertThat(cenario.apoio.get(cliente, "/v1/pendencias/sem-barbeiro").getStatus())
                .isEqualTo(403);
        assertThat(atribuir(barbeiro, cenario.bruno).getStatus()).isEqualTo(403);
    }

    @Test
    void realocacaoEReservaAoMesmoTempoNuncaSobrepoem() throws Exception {
        long outraUnidade = cenario.apoio.unidade(cenario.admin, "Destino da corrida");
        long daBia =
                cenario.id(
                        cenario.agendar(
                                cenario.cliente().token(), SEGUNDA, "14:00", cenario.bruno));
        CenarioDaAgenda.Cliente concorrente = cenario.cliente();
        // Bruno sai; a corrida é pelo horário das 14:00 do novo barbeiro Caio.
        long caio = cenario.barbeiroLogado("Caio").id();

        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        pedidos.add(() ->
                cenario.apoio.post(
                        cenario.admin,
                        "/v1/barbeiros/" + cenario.bruno + "/realocacao?idsPrevia=" + daBia,
                        Map.of("unidadeId", outraUnidade)));
        pedidos.add(() -> cenario.agendar(concorrente.token(), SEGUNDA, "14:00", caio));

        List<Integer> status = aoMesmoTempo(pedidos);

        assertThat(status).doesNotContain(500);
        assertThat(cenario.agendamentosAtivos(caio)).isEqualTo(1);
        Long barbeiroDaBia =
                jdbc.queryForObject(
                        "SELECT barbeiro_id FROM agendamento WHERE id = ?", Long.class, daBia);
        assertThat(barbeiroDaBia).isIn(caio, null);
    }

    private String rota() {
        return "/v1/agendamentos/" + agendamento + "/atribuicao";
    }

    private MockHttpServletResponse atribuir(String token, long barbeiro) throws Exception {
        return cenario.apoio.post(token, rota(), Map.of("barbeiroId", barbeiro));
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
