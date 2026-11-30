package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cancelamento pelo app e pela recepção (SPEC 4.3, P35, ADR-0022). Relógio: sexta 04/12 10:00; o
 * agendamento é na segunda 07/12 10:00 e a unidade pede 2 h de antecedência.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CancelamentoIT {

    /** Segunda 09:00: uma hora antes do início, dentro das 2 h da unidade. */
    private static final Duration FORA_DO_PRAZO = Duration.ofDays(3).minusHours(1);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired ApplicationEvents eventos;

    private CenarioDaAgenda cenario;
    private CenarioDaAgenda.Cliente cliente;
    private long agendamento;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 18);
        cliente = cenario.cliente();
        agendamento = cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
    }

    @Test
    void clienteCancelaDentroDoPrazoEOHorarioVoltaALivre() throws Exception {
        MockHttpServletResponse cancelado = peloCliente(cliente.token());

        assertThat(cancelado.getStatus()).isEqualTo(200);
        JsonNode corpo = cenario.apoio.corpo(cancelado);
        assertThat(corpo.get("dentroDoPrazo").asBoolean()).isTrue();
        assertThat(corpo.get("devolveCredito").asBoolean()).isTrue();
        JsonNode visto = corpo.get("agendamento");
        assertThat(visto.get("status").asString()).isEqualTo("CANCELADO");
        assertThat(visto.get("motivoCancelamento").asString()).isEqualTo("CLIENTE");
        assertThat(visto.get("origemCancelamento").asString()).isEqualTo("APP");
        assertThat(visto.get("canceladoEm").asString()).endsWith("-03:00");
        assertThat(eventos.stream(AgendamentoCanceladoPelaBarbearia.class)).isEmpty();

        CenarioDaAgenda.Cliente outro = cenario.cliente();
        assertThat(cenario.agendar(outro.token(), SEGUNDA, "10:00", cenario.ana).getStatus())
                .isEqualTo(201);
    }

    @Test
    void clienteForaDoPrazoCancelaSemDevolver() throws Exception {
        avancar(FORA_DO_PRAZO);

        JsonNode corpo = cenario.apoio.corpo(peloCliente(cliente.token()));

        assertThat(corpo.get("dentroDoPrazo").asBoolean()).isFalse();
        assertThat(corpo.get("devolveCredito").asBoolean()).isFalse();
    }

    @Test
    void repetirDevolveOMesmoSemNovaAuditoria() throws Exception {
        avancar(FORA_DO_PRAZO);
        JsonNode primeiro = cenario.apoio.corpo(peloCliente(cliente.token()));
        avancar(Duration.ofMinutes(10));

        MockHttpServletResponse repetido = peloCliente(cliente.token());

        assertThat(repetido.getStatus()).isEqualTo(200);
        JsonNode segundo = cenario.apoio.corpo(repetido);
        assertThat(segundo.get("devolveCredito")).isEqualTo(primeiro.get("devolveCredito"));
        assertThat(segundo.get("agendamento").get("canceladoEm"))
                .isEqualTo(primeiro.get("agendamento").get("canceladoEm"));
        assertThat(cenario.auditorias(agendamento, "AGENDAMENTO_CANCELADO")).isEqualTo(1);
    }

    @Test
    void clienteNaoCancelaODeOutroNemDepoisDoInicio() throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        assertThat(peloCliente(outro.token()).getStatus()).isEqualTo(404);

        avancar(Duration.ofDays(3));
        MockHttpServletResponse depois = peloCliente(cliente.token());

        assertThat(depois.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(depois)).isEqualTo("JA_COMECOU");
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");
    }

    @Test
    void barbeariaSempreDevolveEPublicaOEventoSemDadoPessoal() throws Exception {
        avancar(FORA_DO_PRAZO);
        String atendente = cenario.equipe("ATENDENTE");

        MockHttpServletResponse cancelado = pelaEquipe(atendente, "BARBEARIA", null);

        assertThat(cancelado.getStatus()).isEqualTo(200);
        JsonNode corpo = cenario.apoio.corpo(cancelado);
        assertThat(corpo.get("dentroDoPrazo").asBoolean()).isFalse();
        assertThat(corpo.get("devolveCredito").asBoolean()).isTrue();
        assertThat(eventos.stream(AgendamentoCanceladoPelaBarbearia.class))
                .containsExactly(new AgendamentoCanceladoPelaBarbearia(agendamento, cliente.id()));
        String auditoria =
                jdbc.queryForObject(
                        "SELECT depois::text FROM auditoria WHERE entidade = 'agendamento'"
                                + " AND entidade_id = ? AND acao = 'AGENDAMENTO_CANCELADO'",
                        String.class,
                        agendamento);
        assertThat(auditoria).contains("BARBEARIA").doesNotContain(cliente.telefone());
    }

    @Test
    void devolverMesmoAssimSoParaOAdmin() throws Exception {
        avancar(FORA_DO_PRAZO);
        String atendente = cenario.equipe("ATENDENTE");

        assertThat(pelaEquipe(atendente, "CLIENTE", true).getStatus()).isEqualTo(403);
        MockHttpServletResponse peloAdmin = pelaEquipe(cenario.equipe("ADMIN"), "CLIENTE", true);

        assertThat(peloAdmin.getStatus()).isEqualTo(200);
        JsonNode corpo = cenario.apoio.corpo(peloAdmin);
        assertThat(corpo.get("dentroDoPrazo").asBoolean()).isFalse();
        assertThat(corpo.get("devolveCredito").asBoolean()).isTrue();
    }

    @Test
    void equipeSemMotivoDa400EBarbeiroNaoCancela() throws Exception {
        String atendente = cenario.equipe("ATENDENTE");
        String barbeiro = cenario.barbeiroLogado("Caio").token();

        assertThat(pelaEquipe(atendente, null, null).getStatus()).isEqualTo(400);
        assertThat(pelaEquipe(barbeiro, "BARBEARIA", null).getStatus()).isEqualTo(403);
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");
    }

    /** Avança o relógio e entra de novo: o token de acesso vence em minutos. */
    private void avancar(Duration quanto) throws Exception {
        relogio.avancar(quanto);
        cliente =
                new CenarioDaAgenda.Cliente(
                        cenario.apoio.token(cliente.telefone()), cliente.id(), cliente.telefone());
    }

    private MockHttpServletResponse peloCliente(String token) throws Exception {
        return cenario.apoio.post(
                token, "/v1/me/agendamentos/" + agendamento + "/cancelamento", Map.of());
    }

    private MockHttpServletResponse pelaEquipe(String token, String motivo, Boolean devolver)
            throws Exception {
        java.util.Map<String, Object> corpo = new java.util.HashMap<>();
        corpo.put("motivo", motivo);
        corpo.put("devolverMesmoAssim", devolver);
        return cenario.apoio.post(
                token, "/v1/agendamentos/" + agendamento + "/cancelamento", corpo);
    }
}
