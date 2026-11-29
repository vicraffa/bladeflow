package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.HOJE;
import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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

/** {@code Idempotency-Key} na criação de agendamento (ADR-0012, ADR-0021). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class IdempotenciaDaAgendaIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 19);
    }

    @Test
    void mesmaChaveEMesmoCorpoDevolvemOMesmoAgendamento() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        String chave = UUID.randomUUID().toString();

        MockHttpServletResponse primeira = agendar(cliente.token(), "10:00", chave);
        MockHttpServletResponse repetida = agendar(cliente.token(), "10:00", chave);

        assertThat(primeira.getStatus()).isEqualTo(201);
        assertThat(repetida.getStatus()).isEqualTo(201);
        assertThat(id(repetida)).isEqualTo(id(primeira));
        assertThat(cenario.agendamentosAtivos(cenario.ana)).isEqualTo(1);
    }

    @Test
    void mesmaChaveComOutroCorpoERecusada() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        String chave = UUID.randomUUID().toString();
        agendar(cliente.token(), "10:00", chave);

        MockHttpServletResponse outroCorpo = agendar(cliente.token(), "11:00", chave);

        assertThat(outroCorpo.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(outroCorpo)).isEqualTo("CHAVE_IDEMPOTENCIA_REUTILIZADA");
        assertThat(cenario.agendamentosAtivos(cenario.ana)).isEqualTo(1);
    }

    @Test
    void repeticoesSimultaneasComAMesmaChaveCriamUmSo() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        String chave = UUID.randomUUID().toString();
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> respostas = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                respostas.add(
                        executor.submit(() -> {
                            largada.await();
                            return agendar(cliente.token(), "10:00", chave);
                        }));
            }
            largada.countDown();
            List<Long> ids = new ArrayList<>();
            for (Future<MockHttpServletResponse> resposta : respostas) {
                MockHttpServletResponse r = resposta.get(60, TimeUnit.SECONDS);
                assertThat(r.getStatus()).isEqualTo(201);
                ids.add(id(r));
            }
            assertThat(ids).containsOnly(ids.getFirst());
        }
        assertThat(cenario.agendamentosAtivos(cenario.ana)).isEqualTo(1);
    }

    /**
     * Regressão (ordem das conferências): o app repete o envio depois de um tempo, quando o horário
     * já está a menos de 1 h. A repetição devolve o agendamento criado, não
     * ANTECEDENCIA_INSUFICIENTE.
     */
    @Test
    void repeticaoDepoisQueOHorarioEntrouNaAntecedenciaDevolveOCriado() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        String chave = UUID.randomUUID().toString();
        MockHttpServletResponse primeira =
                cenario.agendar(
                        cliente.token(),
                        HOJE,
                        "11:30",
                        List.of(cenario.corte),
                        cenario.ana,
                        null,
                        chave);

        relogio.avancar(Duration.ofMinutes(45));
        String tokenNovo = cenario.apoio.token(cliente.telefone());
        MockHttpServletResponse repetida =
                cenario.agendar(
                        tokenNovo, HOJE, "11:30", List.of(cenario.corte), cenario.ana, null, chave);

        assertThat(primeira.getStatus()).isEqualTo(201);
        assertThat(repetida.getStatus()).isEqualTo(201);
        assertThat(id(repetida)).isEqualTo(id(primeira));
    }

    private MockHttpServletResponse agendar(String token, String hora, String chave)
            throws Exception {
        return cenario.agendar(
                token, SEGUNDA, hora, List.of(cenario.corte), cenario.ana, null, chave);
    }

    private long id(MockHttpServletResponse resposta) throws Exception {
        return cenario.apoio.corpo(resposta).get("id").asLong();
    }
}
