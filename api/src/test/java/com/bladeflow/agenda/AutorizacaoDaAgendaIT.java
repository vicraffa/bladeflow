package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.List;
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
 * Autorização por objeto na agenda (CLAUDE.md, P02): cliente só os próprios (o de outro é 404),
 * barbeiro só a própria agenda e sem telefone, recepção vê tudo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class AutorizacaoDaAgendaIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private CenarioDaAgenda.Cliente cliente;
    private CenarioDaAgenda.Cliente outro;
    private CenarioDaAgenda.BarbeiroLogado caio;
    private long doCliente;
    private long doOutroComOCaio;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 22);
        cliente = cenario.cliente();
        outro = cenario.cliente();
        caio = cenario.barbeiroLogado("Caio");
        doCliente = id(cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana));
        doOutroComOCaio = id(cenario.agendar(outro.token(), SEGUNDA, "11:00", caio.id()));
    }

    @Test
    void clienteVeSoOsProprios() throws Exception {
        JsonNode meus =
                cenario.apoio.corpo(cenario.apoio.get(cliente.token(), "/v1/me/agendamentos"));

        assertThat(meus.get("total").asLong()).isEqualTo(1);
        assertThat(meus.get("itens").get(0).get("id").asLong()).isEqualTo(doCliente);
        assertThat(
                        cenario.apoio
                                .get(cliente.token(), "/v1/me/agendamentos/" + doCliente)
                                .getStatus())
                .isEqualTo(200);
        assertThat(
                        cenario.apoio
                                .get(cliente.token(), "/v1/me/agendamentos/" + doOutroComOCaio)
                                .getStatus())
                .isEqualTo(404);
    }

    @Test
    void clienteNaoVeAAgendaNemOsClientesNemODetalheDaRecepcao() throws Exception {
        for (String rota :
                List.of(
                        "/v1/agenda?inicio=" + SEGUNDA + "&fim=" + SEGUNDA,
                        "/v1/clientes?busca=Pessoa",
                        "/v1/agendamentos/" + doCliente)) {
            assertThat(cenario.apoio.get(cliente.token(), rota).getStatus())
                    .as(rota)
                    .isEqualTo(403);
        }
    }

    @Test
    void barbeiroVeSoAPropriaAgendaSemTelefoneMesmoPedindoOutro() throws Exception {
        MockHttpServletResponse agenda =
                cenario.apoio.get(
                        caio.token(),
                        "/v1/agenda?inicio="
                                + SEGUNDA
                                + "&fim="
                                + SEGUNDA
                                + "&barbeiroId="
                                + cenario.ana);

        JsonNode lista = cenario.apoio.corpo(agenda);
        assertThat(lista.size()).isEqualTo(1);
        assertThat(lista.get(0).get("id").asLong()).isEqualTo(doOutroComOCaio);
        assertThat(lista.get(0).get("clienteTelefone").isNull()).isTrue();
        assertThat(cenario.apoio.get(caio.token(), "/v1/agendamentos/" + doCliente).getStatus())
                .isEqualTo(404);
        assertThat(
                        cenario.apoio
                                .get(caio.token(), "/v1/agendamentos/" + doOutroComOCaio)
                                .getStatus())
                .isEqualTo(200);
    }

    @Test
    void recepcaoVeTudoComTelefone() throws Exception {
        String atendente = cenario.equipe("ATENDENTE");

        JsonNode lista =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente,
                                "/v1/agenda?inicio="
                                        + SEGUNDA
                                        + "&fim="
                                        + SEGUNDA
                                        + "&unidadeId="
                                        + cenario.unidade));

        assertThat(lista.size()).isEqualTo(2);
        assertThat(lista.get(0).get("clienteTelefone").asString()).isEqualTo(cliente.telefone());
        assertThat(
                        cenario.apoio
                                .get(atendente, "/v1/agenda?inicio=" + SEGUNDA + "&fim=2027-01-30")
                                .getStatus())
                .isEqualTo(400);
    }

    @Test
    void semTokenNadaDaAgenda() throws Exception {
        for (String rota :
                List.of(
                        "/v1/agenda?inicio=" + SEGUNDA + "&fim=" + SEGUNDA,
                        "/v1/me/agendamentos",
                        "/v1/agendamentos/" + doCliente,
                        "/v1/unidades/"
                                + cenario.unidade
                                + "/disponibilidade?data="
                                + SEGUNDA
                                + "&servicoIds="
                                + cenario.corte)) {
            assertThat(cenario.apoio.get(null, rota).getStatus()).as(rota).isEqualTo(401);
        }
    }

    private long id(MockHttpServletResponse resposta) throws Exception {
        assertThat(resposta.getStatus()).isEqualTo(201);
        return cenario.apoio.corpo(resposta).get("id").asLong();
    }
}
