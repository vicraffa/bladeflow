package com.bladeflow.cadastro;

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

/** Unidades, funcionamento e exceções (SPEC 3.1, P33). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class UnidadesIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private ApoioDoCadastro apoio;
    private String admin;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 12);
        admin = apoio.entrarComo("ADMIN");
    }

    @Test
    void deveCriarEditarEAuditarComQuemFez() throws Exception {
        MockHttpServletResponse criada =
                apoio.post(
                        admin,
                        "/v1/unidades",
                        Map.of(
                                "nome", "Centro",
                                "endereco", "Rua A, 1",
                                "telefone", "(11) 3333-4444",
                                "antecedenciaCancelamentoHoras", 2));

        assertThat(criada.getStatus()).isEqualTo(201);
        JsonNode corpo = apoio.corpo(criada);
        long id = corpo.get("id").asLong();
        assertThat(corpo.get("telefone").asString()).isEqualTo("+551133334444");
        assertThat(corpo.get("ativa").asBoolean()).isTrue();

        MockHttpServletResponse editada =
                apoio.put(
                        admin,
                        "/v1/unidades/" + id,
                        Map.of(
                                "nome", "Centro novo",
                                "endereco", "Rua B, 2",
                                "telefone", "11333344445",
                                "antecedenciaCancelamentoHoras", 4));
        assertThat(editada.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(editada).get("nome").asString()).isEqualTo("Centro novo");

        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM auditoria a JOIN usuario u ON u.id = a.usuario_id
                                WHERE a.entidade = 'unidade' AND a.entidade_id = ?
                                  AND a.acao IN ('UNIDADE_CRIADA', 'UNIDADE_EDITADA')
                                  AND 'ADMIN' IN (SELECT perfil FROM usuario_perfil WHERE usuario_id = u.id)
                                """,
                                id))
                .isEqualTo(2);
    }

    @Test
    void camposInvalidosSaoRecusados() throws Exception {
        MockHttpServletResponse semNome =
                apoio.post(
                        admin,
                        "/v1/unidades",
                        Map.of(
                                "nome", " ",
                                "endereco", "Rua A, 1",
                                "telefone", "(11) 3333-4444",
                                "antecedenciaCancelamentoHoras", 2));
        MockHttpServletResponse telefoneRuim =
                apoio.post(
                        admin,
                        "/v1/unidades",
                        Map.of(
                                "nome", "X",
                                "endereco", "Rua A, 1",
                                "telefone", "123",
                                "antecedenciaCancelamentoHoras", 2));

        assertThat(semNome.getStatus()).isEqualTo(400);
        assertThat(apoio.codigo(semNome)).isEqualTo("VALIDACAO");
        assertThat(telefoneRuim.getStatus()).isEqualTo(400);
    }

    @Test
    void inativarERecusadoComBarbeiroAtivoESomeParaQuemNaoEAdmin() throws Exception {
        long id = apoio.unidade(admin, "Bairro");
        long barbeiro = apoio.barbeiro(admin, id);
        String cliente = apoio.entrarComo("CLIENTE");

        MockHttpServletResponse recusada =
                apoio.post(admin, "/v1/unidades/" + id + "/inativacao", null);
        assertThat(recusada.getStatus()).isEqualTo(409);
        assertThat(apoio.codigo(recusada)).isEqualTo("UNIDADE_COM_BARBEIROS");

        apoio.post(admin, "/v1/barbeiros/" + barbeiro + "/inativacao", null);
        MockHttpServletResponse inativada =
                apoio.post(admin, "/v1/unidades/" + id + "/inativacao", null);
        assertThat(inativada.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(inativada).get("ativa").asBoolean()).isFalse();
        assertThat(apoio.post(admin, "/v1/unidades/" + id + "/inativacao", null).getStatus())
                .isEqualTo(200);
        assertThat(
                        apoio.contar(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'unidade'"
                                        + " AND entidade_id = ? AND acao = 'UNIDADE_INATIVADA'",
                                id))
                .isEqualTo(1);

        assertThat(ids(apoio.get(cliente, "/v1/unidades"))).doesNotContain(id);
        assertThat(apoio.get(cliente, "/v1/unidades/" + id).getStatus()).isEqualTo(404);
        assertThat(ids(apoio.get(cliente, "/v1/unidades?incluirInativos=true"))).doesNotContain(id);
        assertThat(ids(apoio.get(admin, "/v1/unidades?incluirInativos=true"))).contains(id);

        assertThat(apoio.post(admin, "/v1/unidades/" + id + "/reativacao", null).getStatus())
                .isEqualTo(200);
        assertThat(ids(apoio.get(cliente, "/v1/unidades"))).contains(id);
    }

    @Test
    void funcionamentoAceitaDoisIntervalosNoDiaERecusaSobrepostos() throws Exception {
        long id = apoio.unidade(admin, "Shopping");
        List<Map<String, Object>> semana =
                List.of(
                        Map.of("diaSemana", 1, "inicio", "09:00", "fim", "12:00"),
                        Map.of("diaSemana", 1, "inicio", "13:00", "fim", "19:00"),
                        Map.of("diaSemana", 6, "inicio", "08:00", "fim", "14:00"));

        MockHttpServletResponse definida =
                apoio.put(admin, "/v1/unidades/" + id + "/funcionamento", semana);

        assertThat(definida.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(definida).get(0).get("inicio").asString()).isEqualTo("09:00");
        assertThat(apoio.corpo(apoio.get(admin, "/v1/unidades/" + id)).get("funcionamento").size())
                .isEqualTo(3);

        MockHttpServletResponse sobreposta =
                apoio.put(
                        admin,
                        "/v1/unidades/" + id + "/funcionamento",
                        List.of(
                                Map.of("diaSemana", 2, "inicio", "09:00", "fim", "12:00"),
                                Map.of("diaSemana", 2, "inicio", "11:45", "fim", "13:00")));
        assertThat(sobreposta.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(sobreposta)).isEqualTo("HORARIOS_SOBREPOSTOS");
        assertThat(apoio.corpo(apoio.get(admin, "/v1/unidades/" + id)).get("funcionamento").size())
                .isEqualTo(3);
    }

    /** Regressão: a lista devolvia o funcionamento vazio; só o detalhe trazia a semana. */
    @Test
    void listaTrazOFuncionamentoDeCadaUnidade() throws Exception {
        long comHorario = apoio.unidade(admin, "Com horário");
        long semHorario = apoio.unidade(admin, "Sem horário");
        apoio.put(
                admin,
                "/v1/unidades/" + comHorario + "/funcionamento",
                List.of(
                        Map.of("diaSemana", 1, "inicio", "09:00", "fim", "18:00"),
                        Map.of("diaSemana", 6, "inicio", "09:00", "fim", "14:00")));

        JsonNode lista = apoio.corpo(apoio.get(admin, "/v1/unidades?incluirInativos=true"));

        JsonNode com = unidadeDaLista(lista, comHorario);
        assertThat(com.get("funcionamento").size()).isEqualTo(2);
        assertThat(com.get("funcionamento").get(1).get("diaSemana").asInt()).isEqualTo(6);
        assertThat(com.get("funcionamento").get(1).get("fim").asString()).isEqualTo("14:00");
        assertThat(unidadeDaLista(lista, semHorario).get("funcionamento").size()).isZero();
    }

    private static JsonNode unidadeDaLista(JsonNode lista, long id) {
        return lista.valueStream()
                .filter(u -> u.get("id").asLong() == id)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void horariosForaDaGradeOuInvalidosDao400() throws Exception {
        long id = apoio.unidade(admin, "Grade");
        String rota = "/v1/unidades/" + id + "/funcionamento";

        for (Map<String, Object> intervalo :
                List.<Map<String, Object>>of(
                        Map.of("diaSemana", 1, "inicio", "09:10", "fim", "12:00"),
                        Map.of("diaSemana", 1, "inicio", "12:00", "fim", "09:00"),
                        Map.of("diaSemana", 8, "inicio", "09:00", "fim", "12:00"),
                        Map.of("diaSemana", 1, "inicio", "25:00", "fim", "26:00"))) {
            MockHttpServletResponse recusa = apoio.put(admin, rota, List.of(intervalo));
            assertThat(recusa.getStatus()).as(intervalo.toString()).isEqualTo(400);
            assertThat(apoio.codigo(recusa)).isEqualTo("VALIDACAO");
        }
    }

    @Test
    void excecoesDeDiaFechadoEDeHorarioEspecial() throws Exception {
        long id = apoio.unidade(admin, "Feriados");
        String base = "/v1/unidades/" + id + "/excecoes/";

        MockHttpServletResponse natal =
                apoio.put(admin, base + "2026-12-25", Map.of("motivo", "Natal"));
        assertThat(natal.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(natal).get("fechado").asBoolean()).isTrue();
        apoio.put(
                admin,
                base + "2026-12-24",
                Map.of("abre", "09:00", "fecha", "13:00", "motivo", "Véspera"));
        apoio.put(
                admin,
                base + "2026-12-24",
                Map.of("abre", "08:00", "fecha", "12:00", "motivo", "Véspera"));

        JsonNode lista =
                apoio.corpo(
                        apoio.get(
                                admin,
                                "/v1/unidades/" + id + "/excecoes?de=2026-12-01&ate=2026-12-31"));
        assertThat(lista.size()).isEqualTo(2);
        assertThat(lista.get(0).get("abre").asString()).isEqualTo("08:00");

        assertThat(apoio.delete(admin, base + "2026-12-25").getStatus()).isEqualTo(204);
        assertThat(apoio.delete(admin, base + "2026-12-25").getStatus()).isEqualTo(204);
        assertThat(
                        apoio.corpo(
                                        apoio.get(
                                                admin,
                                                "/v1/unidades/"
                                                        + id
                                                        + "/excecoes?de=2026-12-01&ate=2026-12-31"))
                                .size())
                .isEqualTo(1);

        MockHttpServletResponse soAbertura =
                apoio.put(admin, base + "2026-12-31", Map.of("abre", "09:00", "motivo", "X"));
        assertThat(soAbertura.getStatus()).isEqualTo(400);
    }

    private List<Long> ids(MockHttpServletResponse resposta) throws Exception {
        return apoio.corpo(resposta).valueStream().map(n -> n.get("id").asLong()).toList();
    }
}
