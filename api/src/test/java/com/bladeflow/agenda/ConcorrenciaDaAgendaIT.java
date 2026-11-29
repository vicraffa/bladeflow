package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.ArrayList;
import java.util.List;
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
 * Sem sobreposição nem parcial, por barbeiro e por conta, com pedidos simultâneos (CLAUDE.md, SPEC
 * 6.2, ADR-0011): trava cliente → barbeiros e {@code EXCLUDE} como garantia final. Nunca 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class ConcorrenciaDaAgendaIT {

    private static final int SIMULTANEOS = 6;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 18);
    }

    @Test
    void mesmoBarbeiroEHorarioPorClientesDiferentesCriaUmSo() throws Exception {
        List<CenarioDaAgenda.Cliente> clientes = new ArrayList<>();
        for (int i = 0; i < SIMULTANEOS; i++) {
            clientes.add(cenario.cliente());
        }

        List<Integer> status =
                aoMesmoTempo(
                        clientes.stream()
                                .map(c ->
                                        (Callable<MockHttpServletResponse>)
                                                () ->
                                                        cenario.agendar(
                                                                c.token(),
                                                                SEGUNDA,
                                                                "10:00",
                                                                cenario.ana))
                                .toList());

        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(cenario.agendamentosAtivos(cenario.ana)).isEqualTo(1);
    }

    @Test
    void mesmaContaEmBarbeirosDiferentesNoMesmoHorarioCriaUmSo() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();

        List<Integer> status =
                aoMesmoTempo(
                        List.of(
                                () ->
                                        cenario.agendar(
                                                cliente.token(), SEGUNDA, "10:00", cenario.ana),
                                () ->
                                        cenario.agendar(
                                                cliente.token(), SEGUNDA, "10:15", cenario.bruno),
                                () ->
                                        cenario.agendar(
                                                cliente.token(), SEGUNDA, "10:00", cenario.bruno),
                                () ->
                                        cenario.agendar(
                                                cliente.token(), SEGUNDA, "10:15", cenario.ana)));

        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(
                        cenario.apoio.contar(
                                "SELECT count(*) FROM agendamento WHERE cliente_id = ? AND status = 'AGENDADO'",
                                cliente.id()))
                .isEqualTo(1);
    }

    @Test
    void qualquerUmSimultaneoNuncaColocaDoisNoMesmoBarbeiro() throws Exception {
        List<CenarioDaAgenda.Cliente> clientes = new ArrayList<>();
        for (int i = 0; i < SIMULTANEOS; i++) {
            clientes.add(cenario.cliente());
        }

        List<Integer> status =
                aoMesmoTempo(
                        clientes.stream()
                                .map(c ->
                                        (Callable<MockHttpServletResponse>)
                                                () ->
                                                        cenario.agendar(
                                                                c.token(),
                                                                SEGUNDA,
                                                                "10:00",
                                                                List.of(cenario.corte),
                                                                null,
                                                                null,
                                                                null))
                                .toList());

        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(s -> s == 201).hasSize(2);
        assertThat(cenario.agendamentosAtivos(cenario.ana)).isEqualTo(1);
        assertThat(cenario.agendamentosAtivos(cenario.bruno)).isEqualTo(1);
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
