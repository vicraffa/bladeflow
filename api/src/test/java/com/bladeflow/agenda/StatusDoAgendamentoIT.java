package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.agenda.aplicacao.MarcarNaoAtualizados;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Status do agendamento, job do NAO_ATUALIZADO e concorrência das transições (SPEC 4.2, P01, P35;
 * ADR-0012). Relógio: sexta 04/12 10:00; o agendamento é um Corte na segunda 07/12 10:00–10:30.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class StatusDoAgendamentoIT {

    /** Da sexta 10:00 até a segunda 10:00 (início do agendamento). */
    private static final Duration ATE_O_INICIO = Duration.ofDays(3);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired MarcarNaoAtualizados job;

    private CenarioDaAgenda cenario;
    private String atendente;
    private long agendamento;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 19);
        atendente = cenario.equipe("ATENDENTE");
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        agendamento = cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
    }

    @Test
    void concluirSoDepoisDoInicioERepetirNaoTemEfeito() throws Exception {
        MockHttpServletResponse antes = status(atendente, "CONCLUIDO");
        assertThat(antes.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(antes)).isEqualTo("ANTES_DO_INICIO");

        avancar(ATE_O_INICIO);
        MockHttpServletResponse concluido = status(atendente, "CONCLUIDO");
        MockHttpServletResponse repetido = status(atendente, "CONCLUIDO");

        assertThat(concluido.getStatus()).isEqualTo(200);
        assertThat(cenario.apoio.corpo(concluido).get("status").asString()).isEqualTo("CONCLUIDO");
        assertThat(repetido.getStatus()).isEqualTo(200);
        assertThat(cenario.auditorias(agendamento, "AGENDAMENTO_STATUS_ALTERADO")).isEqualTo(1);
    }

    @Test
    void statusFinalNaoMuda() throws Exception {
        avancar(ATE_O_INICIO);
        status(atendente, "NAO_COMPARECEU");

        MockHttpServletResponse concluir = status(atendente, "CONCLUIDO");
        MockHttpServletResponse cancelar = cancelamento(atendente, "BARBEARIA");

        assertThat(concluir.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(concluir)).isEqualTo("STATUS_INVALIDO");
        assertThat(cancelar.getStatus()).isEqualTo(422);
        assertThat(cenario.status(agendamento)).isEqualTo("NAO_COMPARECEU");
    }

    @Test
    void statusInvalidoOuSemPermissao() throws Exception {
        // Perfil e status pedido são conferidos antes do horário: o relógio não precisa andar.
        String barbeiro = cenario.barbeiroLogado("Caio").token();
        CenarioDaAgenda.Cliente cliente = cenario.cliente();

        assertThat(status(atendente, "AGENDADO").getStatus()).isEqualTo(400);
        assertThat(status(barbeiro, "CONCLUIDO").getStatus()).isEqualTo(403);
        assertThat(status(cliente.token(), "CONCLUIDO").getStatus()).isEqualTo(403);
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");
    }

    @Test
    void jobMarcaSoOQueVenceuHaUmaHoraEAEquipeCorrige() throws Exception {
        // Fim 10:30; o job só marca a partir de 11:30.
        avancar(ATE_O_INICIO.plusMinutes(89));
        job.executar();
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");

        avancar(Duration.ofMinutes(1));
        assertThat(job.executar()).isGreaterThanOrEqualTo(1);
        assertThat(cenario.status(agendamento)).isEqualTo("NAO_ATUALIZADO");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade_id = ?"
                                        + " AND acao = 'AGENDAMENTO_STATUS_ALTERADO'"
                                        + " AND usuario_id IS NULL",
                                Integer.class,
                                agendamento))
                .isEqualTo(1);

        MockHttpServletResponse corrigido = status(atendente, "NAO_COMPARECEU");

        assertThat(corrigido.getStatus()).isEqualTo(200);
        assertThat(cenario.status(agendamento)).isEqualTo("NAO_COMPARECEU");
        job.executar();
        assertThat(cenario.status(agendamento)).isEqualTo("NAO_COMPARECEU");
    }

    @Test
    void peloAgendadorTambemGravaAAuditoria() throws Exception {
        avancar(ATE_O_INICIO.plusMinutes(90));
        job.agendado();

        assertThat(cenario.status(agendamento)).isEqualTo("NAO_ATUALIZADO");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade_id = ?"
                                        + " AND acao = 'AGENDAMENTO_STATUS_ALTERADO'"
                                        + " AND usuario_id IS NULL",
                                Integer.class,
                                agendamento))
                .isEqualTo(1);
    }

    @Test
    void correcaoParaCanceladoPedeOMotivo() throws Exception {
        avancar(ATE_O_INICIO.plusHours(2));
        job.executar();

        Map<String, Object> semMotivo = Map.of("status", "CANCELADO");
        assertThat(cenario.patch(atendente, rota(), semMotivo).getStatus()).isEqualTo(400);
        MockHttpServletResponse cancelado =
                cenario.patch(
                        atendente, rota(), Map.of("status", "CANCELADO", "motivo", "CLIENTE"));

        assertThat(cancelado.getStatus()).isEqualTo(200);
        assertThat(cenario.apoio.corpo(cancelado).get("motivoCancelamento").asString())
                .isEqualTo("CLIENTE");
    }

    @Test
    void cancelarEConcluirAoMesmoTempoSoUmVence() throws Exception {
        avancar(ATE_O_INICIO);
        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            pedidos.add(() -> status(atendente, "CONCLUIDO"));
            pedidos.add(() -> cancelamento(atendente, "BARBEARIA"));
        }

        List<Integer> respostas = aoMesmoTempo(pedidos);

        assertThat(respostas).containsOnly(200, 422);
        String final_ = cenario.status(agendamento);
        assertThat(final_).isIn("CONCLUIDO", "CANCELADO");
        int mudancas =
                cenario.auditorias(agendamento, "AGENDAMENTO_STATUS_ALTERADO")
                        + cenario.auditorias(agendamento, "AGENDAMENTO_CANCELADO");
        assertThat(mudancas).isEqualTo(1);
    }

    @Test
    void jobEConclusaoManualAoMesmoTempoAManualValeSemErro() throws Exception {
        avancar(ATE_O_INICIO.plusHours(2));
        List<Callable<MockHttpServletResponse>> pedidos = new ArrayList<>();
        pedidos.add(() -> status(atendente, "CONCLUIDO"));
        pedidos.add(() -> {
            job.executar();
            return new MockHttpServletResponse();
        });

        List<Integer> respostas = aoMesmoTempo(pedidos);

        assertThat(respostas).containsOnly(200);
        assertThat(cenario.status(agendamento)).isEqualTo("CONCLUIDO");
    }

    /** Avança o relógio e a atendente entra de novo: o token de acesso vence em minutos. */
    private void avancar(Duration quanto) throws Exception {
        relogio.avancar(quanto);
        atendente = cenario.equipe("ATENDENTE");
    }

    private String rota() {
        return "/v1/agendamentos/" + agendamento + "/status";
    }

    private MockHttpServletResponse status(String token, String status) throws Exception {
        return cenario.patch(token, rota(), Map.of("status", status));
    }

    private MockHttpServletResponse cancelamento(String token, String motivo) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("motivo", motivo);
        return cenario.apoio.post(
                token, "/v1/agendamentos/" + agendamento + "/cancelamento", corpo);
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
