package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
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
 * Moldura da grade do painel: funcionamento com a exceção aplicada, expediente por barbeiro
 * (funcionamento ∩ jornada) e bloqueios com o motivo; só a recepção.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class GradeDoDiaIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private String atendente;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 34);
        atendente = cenario.equipe("ATENDENTE");
    }

    @Test
    void expedienteEBloqueiosDoDia() throws Exception {
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.ana + "/bloqueios",
                Map.of(
                        "inicio", SEGUNDA + "T10:00:00-03:00",
                        "fim", SEGUNDA + "T11:00:00-03:00",
                        "motivo", "Reunião"));

        JsonNode grade = grade(SEGUNDA);

        assertThat(grade.get("funcionamento").toString())
                .isEqualTo("[{\"inicio\":\"09:00\",\"fim\":\"19:00\"}]");
        JsonNode ana = coluna(grade, cenario.ana);
        assertThat(ana.get("nome").asString()).isEqualTo("Ana");
        assertThat(ana.get("expediente").toString())
                .isEqualTo(
                        "[{\"inicio\":\"09:00\",\"fim\":\"12:00\"},"
                                + "{\"inicio\":\"13:00\",\"fim\":\"18:00\"}]");
        assertThat(ana.get("bloqueios")).hasSize(1);
        assertThat(ana.get("bloqueios").get(0).get("motivo").asString()).isEqualTo("Reunião");
        assertThat(ana.get("bloqueios").get(0).get("inicio").asString())
                .isEqualTo(SEGUNDA + "T10:00:00-03:00");
        assertThat(coluna(grade, cenario.bruno).get("bloqueios")).isEmpty();
    }

    @Test
    void excecaoDaUnidadeCortaOExpediente() throws Exception {
        String base = "/v1/unidades/" + cenario.unidade + "/excecoes/";
        cenario.apoio.put(cenario.admin, base + SEGUNDA, Map.of("motivo", "Feriado"));
        cenario.apoio.put(
                cenario.admin,
                base + "2026-12-08",
                Map.of("abre", "09:00", "fecha", "11:00", "motivo", "Meio período"));

        JsonNode fechado = grade(SEGUNDA);
        assertThat(fechado.get("funcionamento")).isEmpty();
        assertThat(coluna(fechado, cenario.ana).get("expediente")).isEmpty();

        assertThat(coluna(grade("2026-12-08"), cenario.bruno).get("expediente").toString())
                .isEqualTo("[{\"inicio\":\"09:00\",\"fim\":\"11:00\"}]");
    }

    @Test
    void soARecepcao() throws Exception {
        String barbeiro = cenario.barbeiroLogado("Caio").token();
        String rota = "/v1/agenda/grade?unidadeId=" + cenario.unidade + "&data=" + SEGUNDA;

        assertThat(cenario.apoio.get(barbeiro, rota).getStatus()).isEqualTo(403);
        assertThat(cenario.apoio.get(cenario.admin, rota).getStatus()).isEqualTo(200);
        assertThat(
                        cenario.apoio
                                .get(atendente, "/v1/agenda/grade?unidadeId=999999&data=" + SEGUNDA)
                                .getStatus())
                .isEqualTo(404);
    }

    @Test
    void barbeiroVeSoAPropriaColunaComBloqueios() throws Exception {
        CenarioDaAgenda.BarbeiroLogado caio = cenario.barbeiroLogado("Caio");
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + caio.id() + "/bloqueios",
                Map.of(
                        "inicio", SEGUNDA + "T15:00:00-03:00",
                        "fim", SEGUNDA + "T16:00:00-03:00",
                        "motivo", "Médico"));

        JsonNode grade =
                cenario.apoio.corpo(
                        cenario.apoio.get(caio.token(), "/v1/me/grade?data=" + SEGUNDA));

        assertThat(grade.get("funcionamento").toString())
                .isEqualTo("[{\"inicio\":\"09:00\",\"fim\":\"19:00\"}]");
        assertThat(grade.get("barbeiros")).hasSize(1);
        JsonNode coluna = grade.get("barbeiros").get(0);
        assertThat(coluna.get("id").asLong()).isEqualTo(caio.id());
        assertThat(coluna.get("expediente").toString())
                .isEqualTo("[{\"inicio\":\"09:00\",\"fim\":\"19:00\"}]");
        assertThat(coluna.get("bloqueios").get(0).get("motivo").asString()).isEqualTo("Médico");
    }

    @Test
    void barbeiroSemCadastroRecebeGradeVazia() throws Exception {
        String telefone = cenario.apoio.telefone();
        cenario.apoio.usuario(telefone, "BARBEIRO");

        JsonNode grade =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                cenario.apoio.token(telefone), "/v1/me/grade?data=" + SEGUNDA));

        assertThat(grade.get("funcionamento")).isEmpty();
        assertThat(grade.get("barbeiros")).isEmpty();
    }

    @Test
    void minhaGradeSoDoBarbeiro() throws Exception {
        String rota = "/v1/me/grade?data=" + SEGUNDA;
        assertThat(cenario.apoio.get(atendente, rota).getStatus()).isEqualTo(403);
        assertThat(cenario.apoio.get(cenario.admin, rota).getStatus()).isEqualTo(403);
        assertThat(cenario.apoio.get(cenario.cliente().token(), rota).getStatus()).isEqualTo(403);
    }

    private JsonNode grade(String data) throws Exception {
        return cenario.apoio.corpo(
                cenario.apoio.get(
                        atendente,
                        "/v1/agenda/grade?unidadeId=" + cenario.unidade + "&data=" + data));
    }

    private static JsonNode coluna(JsonNode grade, long barbeiro) {
        return grade.get("barbeiros")
                .valueStream()
                .filter(c -> c.get("id").asLong() == barbeiro)
                .findFirst()
                .orElseThrow();
    }
}
