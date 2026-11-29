package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.HOJE;
import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.List;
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
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reserva avulsa pelo app e pelo painel (SPEC 4.1, 6.2; ADR-0021). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CriarAgendamentoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 17);
    }

    @Test
    void peloAppOClienteEOdaContaEAOrigemEApp() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        CenarioDaAgenda.Cliente outro = cenario.cliente();

        MockHttpServletResponse criado =
                cenario.agendar(
                        cliente.token(),
                        SEGUNDA,
                        "10:00",
                        List.of(cenario.corte, cenario.barba),
                        cenario.ana,
                        outro.id(),
                        null);

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = cenario.apoio.corpo(criado);
        assertThat(corpo.get("clienteId").asLong()).isEqualTo(cliente.id());
        assertThat(corpo.get("origem").asString()).isEqualTo("APP");
        assertThat(corpo.get("status").asString()).isEqualTo("AGENDADO");
        assertThat(corpo.get("semPreferencia").asBoolean()).isFalse();
        assertThat(corpo.get("inicio").asString()).isEqualTo(SEGUNDA + "T10:00:00-03:00");
        assertThat(corpo.get("fim").asString()).isEqualTo(SEGUNDA + "T10:45:00-03:00");
        assertThat(corpo.get("total").asString()).isEqualTo("65.00");
        assertThat(corpo.get("itens").get(0).get("preco").asString()).isEqualTo("40.00");
        assertThat(corpo.get("clienteTelefone").isNull()).isTrue();

        long id = corpo.get("id").asLong();
        String depois =
                jdbc.queryForObject(
                        "SELECT depois::text FROM auditoria WHERE entidade = 'agendamento'"
                                + " AND entidade_id = ? AND acao = 'AGENDAMENTO_CRIADO'",
                        String.class,
                        id);
        assertThat(depois)
                .doesNotContain("Pessoa de teste")
                .doesNotContain(cliente.telefone().substring(3));
        assertThat(
                        cenario.apoio.contar(
                                "SELECT count(*) FROM agendamento a JOIN cliente c ON c.id = a.cliente_id"
                                        + " WHERE a.id = ? AND a.criado_por = c.usuario_id",
                                id))
                .isEqualTo(1);
    }

    @Test
    void pelaRecepcaoComOClienteEscolhidoEOTelefoneNaResposta() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        CenarioDaAgenda.SessaoPainel atendente = cenario.painel("ATENDENTE");

        MockHttpServletResponse criado =
                cenario.agendarPeloPainel(atendente, SEGUNDA, "15:00", cenario.bruno, cliente.id());

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = cenario.apoio.corpo(criado);
        assertThat(corpo.get("origem").asString()).isEqualTo("PAINEL");
        assertThat(corpo.get("clienteTelefone").asString()).isEqualTo(cliente.telefone());
        assertThat(corpo.get("total").asString()).isEqualTo("50.00");
    }

    @Test
    void horarioOcupadoContaSobrepostaForaDaJanelaEBloqueioSao409() throws Exception {
        CenarioDaAgenda.Cliente primeiro = cenario.cliente();
        CenarioDaAgenda.Cliente segundo = cenario.cliente();
        cenario.agendar(primeiro.token(), SEGUNDA, "10:00", cenario.ana);
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.bruno + "/bloqueios",
                Map.of(
                        "inicio", SEGUNDA + "T16:00:00-03:00",
                        "fim", SEGUNDA + "T17:00:00-03:00",
                        "motivo", "Curso"));

        MockHttpServletResponse ocupado =
                cenario.agendar(segundo.token(), SEGUNDA, "10:15", cenario.ana);
        MockHttpServletResponse contaSobreposta =
                cenario.agendar(primeiro.token(), SEGUNDA, "10:15", cenario.bruno);
        MockHttpServletResponse almoco =
                cenario.agendar(segundo.token(), SEGUNDA, "12:00", cenario.ana);
        MockHttpServletResponse bloqueado =
                cenario.agendar(segundo.token(), SEGUNDA, "16:30", cenario.bruno);

        for (MockHttpServletResponse r : List.of(ocupado, almoco, bloqueado)) {
            assertThat(r.getStatus()).isEqualTo(409);
            assertThat(cenario.apoio.codigo(r)).isEqualTo("HORARIO_INDISPONIVEL");
        }
        assertThat(contaSobreposta.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(contaSobreposta)).isEqualTo("AGENDAMENTO_SOBREPOSTO_CONTA");
    }

    @Test
    void antecedenciaHorizonteEGrade() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();

        MockHttpServletResponse emMeiaHora =
                cenario.agendar(cliente.token(), HOJE, "10:30", cenario.bruno);
        MockHttpServletResponse longeDemais =
                cenario.agendar(cliente.token(), "2027-01-05", "10:00", cenario.bruno);
        MockHttpServletResponse foraDaGrade =
                cenario.agendar(cliente.token(), SEGUNDA, "10:10", cenario.bruno);
        MockHttpServletResponse emUmaHora =
                cenario.agendar(cliente.token(), HOJE, "11:00", cenario.bruno);

        assertThat(emMeiaHora.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(emMeiaHora)).isEqualTo("ANTECEDENCIA_INSUFICIENTE");
        assertThat(longeDemais.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(longeDemais)).isEqualTo("FORA_DO_HORIZONTE");
        assertThat(foraDaGrade.getStatus()).isEqualTo(400);
        assertThat(emUmaHora.getStatus()).isEqualTo(201);
    }

    @Test
    void barbeiroQueNaoFazOServicoOuDeOutraUnidadeE422() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        long outraUnidade = cenario.apoio.unidade(cenario.admin, "Outra");
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.ana + "/realocacao",
                Map.of("unidadeId", outraUnidade));

        MockHttpServletResponse naoFaz =
                cenario.agendar(
                        cliente.token(),
                        SEGUNDA,
                        "10:00",
                        List.of(cenario.barba),
                        cenario.bruno,
                        null,
                        null);
        MockHttpServletResponse outraUnidadeResposta =
                cenario.agendar(cliente.token(), SEGUNDA, "10:00", cenario.ana);

        assertThat(naoFaz.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(naoFaz)).isEqualTo("BARBEIRO_INDISPONIVEL");
        assertThat(outraUnidadeResposta.getStatus()).isEqualTo(422);
    }

    @Test
    void barbeiroNaoAgendaEPainelSemClienteE400() throws Exception {
        CenarioDaAgenda.BarbeiroLogado barbeiro = cenario.barbeiroLogado("Caio");
        CenarioDaAgenda.SessaoPainel atendente = cenario.painel("ATENDENTE");

        MockHttpServletResponse peloBarbeiro =
                cenario.agendar(barbeiro.token(), SEGUNDA, "10:00", cenario.bruno);
        MockHttpServletResponse semCliente =
                cenario.agendarPeloPainel(atendente, SEGUNDA, "10:00", cenario.bruno, null);

        assertThat(peloBarbeiro.getStatus()).isEqualTo(403);
        assertThat(semCliente.getStatus()).isEqualTo(400);
    }

    @Test
    void qualquerUmFicaComQuemTemMenosAtendimentosNoDia() throws Exception {
        cenario.agendar(cenario.cliente().token(), SEGUNDA, "09:00", cenario.bruno);

        MockHttpServletResponse criado =
                cenario.agendar(
                        cenario.cliente().token(),
                        SEGUNDA,
                        "15:00",
                        List.of(cenario.corte),
                        null,
                        null,
                        null);

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = cenario.apoio.corpo(criado);
        assertThat(corpo.get("barbeiroId").asLong()).isEqualTo(cenario.ana);
        assertThat(corpo.get("barbeiroNome").asString()).isEqualTo("Ana");
        assertThat(corpo.get("semPreferencia").asBoolean()).isTrue();
        assertThat(corpo.get("total").asString()).isEqualTo("40.00");
    }
}
