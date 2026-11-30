package com.bladeflow.assinatura;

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

/** Planos (SPEC 4.4): escrita só ADMIN; inativo some para quem não é ADMIN. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class PlanosIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAssinatura cenario;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAssinatura(mvc, json, jdbc, senhas, 27);
    }

    @Test
    void criaComItensEIlimitadoEEdita() throws Exception {
        JsonNode plano =
                cenario.apoio.corpo(
                        cenario.apoio.get(cenario.admin, "/v1/planos/" + cenario.plano));

        assertThat(plano.get("preco").asString()).isEqualTo("99.90");
        assertThat(plano.get("itens").get(0).get("nome").asString()).isEqualTo("Corte");
        assertThat(plano.get("itens").get(1).get("quantidadePorCiclo").isNull()).isTrue();

        MockHttpServletResponse editado =
                cenario.apoio.put(
                        cenario.admin,
                        "/v1/planos/" + cenario.plano,
                        cenario.corpoDoPlano("Trimestral", "279.00", 3));
        assertThat(cenario.apoio.corpo(editado).get("duracaoMeses").asInt()).isEqualTo(3);
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'plano'"
                                        + " AND entidade_id = ?",
                                Integer.class,
                                cenario.plano))
                .isEqualTo(2);
    }

    @Test
    void validacoes() throws Exception {
        Map<String, Object> precoRuim =
                new java.util.HashMap<>(cenario.corpoDoPlano("X", "9.999", 1));
        Map<String, Object> semItens =
                new java.util.HashMap<>(cenario.corpoDoPlano("X", "10.00", 1));
        semItens.put("itens", List.of());
        Map<String, Object> repetido =
                new java.util.HashMap<>(cenario.corpoDoPlano("X", "10.00", 1));
        repetido.put(
                "itens",
                List.of(Map.of("servicoId", cenario.corte), Map.of("servicoId", cenario.corte)));

        assertThat(cenario.apoio.post(cenario.admin, "/v1/planos", precoRuim).getStatus())
                .isEqualTo(400);
        assertThat(cenario.apoio.post(cenario.admin, "/v1/planos", semItens).getStatus())
                .isEqualTo(400);
        assertThat(cenario.apoio.post(cenario.admin, "/v1/planos", repetido).getStatus())
                .isEqualTo(400);
    }

    @Test
    void inativoSomeParaQuemNaoEAdminESoOAdminEscreve() throws Exception {
        String atendente = cenario.apoio.entrarComo("ATENDENTE");
        cenario.apoio.post(cenario.admin, "/v1/planos/" + cenario.plano + "/inativacao", null);

        JsonNode lista = cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/planos"));

        assertThat(lista.valueStream().map(p -> p.get("id").asLong()))
                .doesNotContain(cenario.plano);
        assertThat(cenario.apoio.get(atendente, "/v1/planos/" + cenario.plano).getStatus())
                .isEqualTo(404);
        assertThat(
                        cenario.apoio
                                .post(
                                        atendente,
                                        "/v1/planos",
                                        cenario.corpoDoPlano("Y", "10.00", 1))
                                .getStatus())
                .isEqualTo(403);
    }
}
