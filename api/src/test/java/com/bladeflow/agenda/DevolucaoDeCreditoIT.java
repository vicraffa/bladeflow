package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.agenda.aplicacao.MarcarNaoAtualizados;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Devolução e consumo do crédito (SPEC 4.2, 4.3; P01, P35, P38). Corte coberto na segunda 07/12
 * 10:00; a unidade de teste pede 2 h de antecedência para cancelar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class DevolucaoDeCreditoIT {

    /** Segunda 09:00: uma hora antes, fora das 2 h. */
    private static final Duration FORA_DO_PRAZO = Duration.ofDays(3).minusHours(1);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired MarcarNaoAtualizados job;

    private CenarioDaAgenda cenario;
    private AssinaturaDoCenario assinatura;
    private CenarioDaAgenda.Cliente cliente;
    private long agendamento;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 29);
        assinatura = new AssinaturaDoCenario(cenario);
        cliente = cenario.cliente();
        assinatura.contratar(cliente.id(), 2, 3);
        agendamento = cenario.id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
    }

    @Test
    void clienteDentroDoPrazoDevolveUmaVezSo() throws Exception {
        String rota = "/v1/me/agendamentos/" + agendamento + "/cancelamento";
        cenario.apoio.post(cliente.token(), rota, Map.of());
        cenario.apoio.post(cliente.token(), rota, Map.of());

        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isZero();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT credito_devolvido_em IS NOT NULL FROM agendamento_item"
                                        + " WHERE agendamento_id = ?",
                                Boolean.class,
                                agendamento))
                .isTrue();
    }

    @Test
    void clienteForaDoPrazoNaoDevolveEOSaldoMostraUsado() throws Exception {
        relogio.avancar(FORA_DO_PRAZO);
        String token = cenario.apoio.token(cliente.telefone());

        cenario.apoio.post(token, "/v1/me/agendamentos/" + agendamento + "/cancelamento", Map.of());

        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
        JsonNode corte =
                cenario.apoio
                        .corpo(cenario.apoio.get(token, "/v1/me/assinatura"))
                        .get("cicloAtual")
                        .get("saldos")
                        .get(0);
        assertThat(corte.get("usado").asInt()).isEqualTo(1);
        assertThat(corte.get("reservado").asInt()).isZero();
    }

    @Test
    void barbeariaEOAdminDevolvemForaDoPrazo() throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        assinatura.contratar(outro.id(), 2, 3);
        long doOutro = cenario.id(cenario.agendar(outro.token(), SEGUNDA, "11:00", cenario.ana));
        relogio.avancar(FORA_DO_PRAZO);
        String atendente = cenario.equipe("ATENDENTE");
        String admin = cenario.equipe("ADMIN");

        cenario.apoio.post(
                atendente,
                "/v1/agendamentos/" + agendamento + "/cancelamento",
                Map.of("motivo", "BARBEARIA"));
        cenario.apoio.post(
                admin,
                "/v1/agendamentos/" + doOutro + "/cancelamento",
                Map.of("motivo", "CLIENTE", "devolverMesmoAssim", true));

        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isZero();
        assertThat(assinatura.usada(outro.id(), cenario.corte)).isZero();
    }

    @Test
    void faltaConsomeENaoAtualizadoSegueReservadoAteACorrecao() throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        assinatura.contratar(outro.id(), 2, 3);
        long doOutro = cenario.id(cenario.agendar(outro.token(), SEGUNDA, "11:00", cenario.ana));
        relogio.avancar(Duration.ofDays(3).plusHours(3));
        String atendente = cenario.equipe("ATENDENTE");

        cenario.patch(
                atendente,
                "/v1/agendamentos/" + agendamento + "/status",
                Map.of("status", "NAO_COMPARECEU"));
        job.executar();
        assertThat(cenario.status(doOutro)).isEqualTo("NAO_ATUALIZADO");
        assertThat(assinatura.usada(outro.id(), cenario.corte)).isEqualTo(1);

        cenario.patch(
                atendente,
                "/v1/agendamentos/" + doOutro + "/status",
                Map.of("status", "CANCELADO", "motivo", "BARBEARIA"));

        assertThat(assinatura.usada(cliente.id(), cenario.corte)).isEqualTo(1);
        assertThat(assinatura.usada(outro.id(), cenario.corte)).isZero();
    }
}
