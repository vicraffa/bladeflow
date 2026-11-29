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

/** Horários livres (SPEC 4.1, P04, P34). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class DisponibilidadeIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 16);
    }

    @Test
    void janelaEOFuncionamentoComAJornadaComOAlmocoFora() throws Exception {
        List<String> horas =
                cenario.horas(
                        cenario.disponibilidade(
                                cenario.admin, SEGUNDA, List.of(cenario.corte), cenario.ana));

        assertThat(horas.getFirst()).isEqualTo("09:00");
        assertThat(horas)
                .contains("11:30", "13:00", "17:30")
                .doesNotContain("11:45", "12:00", "12:30", "17:45");
        assertThat(horas).hasSize(11 + 19);
    }

    @Test
    void doisServicosSomamADuracaoECabemInteiros() throws Exception {
        MockHttpServletResponse resposta =
                cenario.disponibilidade(
                        cenario.admin, SEGUNDA, List.of(cenario.corte, cenario.barba), cenario.ana);

        assertThat(cenario.apoio.corpo(resposta).get("duracaoMinutos").asInt()).isEqualTo(45);
        assertThat(cenario.horas(resposta)).contains("11:15").doesNotContain("11:30");
        assertThat(cenario.horario(resposta, "11:15").get("aPartirDe").asString())
                .isEqualTo("65.00");
    }

    @Test
    void bloqueioEAgendamentoExistenteTiramHorarios() throws Exception {
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.ana + "/bloqueios",
                Map.of(
                        "inicio", SEGUNDA + "T10:00:00-03:00",
                        "fim", SEGUNDA + "T11:00:00-03:00",
                        "motivo", "Reunião"));
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        assertThat(cenario.agendar(cliente.token(), SEGUNDA, "14:00", cenario.ana).getStatus())
                .isEqualTo(201);

        List<String> horas =
                cenario.horas(
                        cenario.disponibilidade(
                                cenario.admin, SEGUNDA, List.of(cenario.corte), cenario.ana));

        assertThat(horas).contains("09:30", "11:00", "13:30", "14:30");
        assertThat(horas).doesNotContain("09:45", "10:00", "10:45", "13:45", "14:00", "14:15");
    }

    @Test
    void excecaoDoDiaSubstituiASemana() throws Exception {
        String base = "/v1/unidades/" + cenario.unidade + "/excecoes/";
        cenario.apoio.put(cenario.admin, base + SEGUNDA, Map.of("motivo", "Feriado"));
        cenario.apoio.put(
                cenario.admin,
                base + "2026-12-08",
                Map.of("abre", "09:00", "fecha", "11:00", "motivo", "Meio período"));

        assertThat(
                        cenario.horas(
                                cenario.disponibilidade(
                                        cenario.admin, SEGUNDA, List.of(cenario.corte), null)))
                .isEmpty();
        List<String> terca =
                cenario.horas(
                        cenario.disponibilidade(
                                cenario.admin, "2026-12-08", List.of(cenario.corte), null));
        assertThat(terca.getFirst()).isEqualTo("09:00");
        assertThat(terca.getLast()).isEqualTo("10:30");
    }

    @Test
    void respeitaUmaHoraDeAntecedenciaEOHorizonteDeUmMes() throws Exception {
        List<String> hoje =
                cenario.horas(
                        cenario.disponibilidade(
                                cenario.admin, HOJE, List.of(cenario.corte), cenario.bruno));
        MockHttpServletResponse depoisDeUmMes =
                cenario.disponibilidade(cenario.admin, "2027-01-05", List.of(cenario.corte), null);
        MockHttpServletResponse ontem =
                cenario.disponibilidade(cenario.admin, "2026-12-03", List.of(cenario.corte), null);

        assertThat(hoje.getFirst()).isEqualTo("11:00");
        assertThat(depoisDeUmMes.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(depoisDeUmMes)).isEqualTo("FORA_DO_HORIZONTE");
        assertThat(ontem.getStatus()).isEqualTo(422);
        assertThat(
                        cenario.disponibilidade(
                                        cenario.admin, "2027-01-04", List.of(cenario.corte), null)
                                .getStatus())
                .isEqualTo(200);
    }

    @Test
    void qualquerUmMostraOMenorPrecoEntreOsLivresDoHorario() throws Exception {
        MockHttpServletResponse resposta =
                cenario.disponibilidade(cenario.admin, SEGUNDA, List.of(cenario.corte), null);

        JsonNode dasDez = cenario.horario(resposta, "10:00");
        JsonNode dasDoze = cenario.horario(resposta, "12:00");
        assertThat(dasDez.get("aPartirDe").asString()).isEqualTo("40.00");
        assertThat(dasDez.get("barbeiroIds").size()).isEqualTo(2);
        assertThat(dasDoze.get("aPartirDe").asString()).isEqualTo("50.00");
        assertThat(dasDoze.get("barbeiroIds").get(0).asLong()).isEqualTo(cenario.bruno);
        assertThat(cenario.apoio.corpo(resposta).get("barbeiros").size()).isEqualTo(2);
    }

    @Test
    void barbeiroQueNaoFazUmServicoFicaDeForaComOMotivo() throws Exception {
        MockHttpServletResponse resposta =
                cenario.disponibilidade(
                        cenario.admin, SEGUNDA, List.of(cenario.corte, cenario.barba), null);
        MockHttpServletResponse pedindoOBruno =
                cenario.disponibilidade(
                        cenario.admin,
                        SEGUNDA,
                        List.of(cenario.corte, cenario.barba),
                        cenario.bruno);

        JsonNode deFora = cenario.apoio.corpo(resposta).get("deFora");
        assertThat(deFora.size()).isEqualTo(1);
        assertThat(deFora.get(0).get("id").asLong()).isEqualTo(cenario.bruno);
        assertThat(deFora.get(0).get("servicosQueNaoFaz").get(0).asString()).isEqualTo("Barba");
        assertThat(pedindoOBruno.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(pedindoOBruno)).isEqualTo("BARBEIRO_INDISPONIVEL");
    }

    @Test
    void unidadeInativaResponde404() throws Exception {
        long vazia = cenario.apoio.unidade(cenario.admin, "Sem barbeiros");
        cenario.apoio.post(cenario.admin, "/v1/unidades/" + vazia + "/inativacao", null);

        MockHttpServletResponse resposta =
                cenario.apoio.get(
                        cenario.admin,
                        "/v1/unidades/"
                                + vazia
                                + "/disponibilidade?data="
                                + SEGUNDA
                                + "&servicoIds="
                                + cenario.corte);

        assertThat(resposta.getStatus()).isEqualTo(404);
    }
}
