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
import tools.jackson.databind.json.JsonMapper;

/** Catálogo de serviços (SPEC 3.1). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class ServicosIT {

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
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 13);
        admin = apoio.entrarComo("ADMIN");
    }

    @Test
    void deveCriarComPrecoEmStringEEditar() throws Exception {
        MockHttpServletResponse criado =
                apoio.post(
                        admin,
                        "/v1/servicos",
                        Map.of("nome", "Corte", "duracaoMinutos", 45, "precoReferencia", "59.9"));

        assertThat(criado.getStatus()).isEqualTo(201);
        assertThat(apoio.corpo(criado).get("precoReferencia").asString()).isEqualTo("59.90");
        long id = apoio.corpo(criado).get("id").asLong();

        MockHttpServletResponse editado =
                apoio.put(
                        admin,
                        "/v1/servicos/" + id,
                        Map.of("nome", "Corte", "duracaoMinutos", 30, "precoReferencia", "50"));
        assertThat(editado.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(editado).get("duracaoMinutos").asInt()).isEqualTo(30);
        assertThat(apoio.corpo(editado).get("precoReferencia").asString()).isEqualTo("50.00");
    }

    @Test
    void duracaoForaDaGradeEPrecoInvalidoDao400() throws Exception {
        for (Map<String, Object> pedido :
                List.<Map<String, Object>>of(
                        Map.of("nome", "A", "duracaoMinutos", 40, "precoReferencia", "10.00"),
                        Map.of("nome", "A", "duracaoMinutos", 0, "precoReferencia", "10.00"),
                        Map.of("nome", "A", "duracaoMinutos", 30, "precoReferencia", "-1"),
                        Map.of("nome", "A", "duracaoMinutos", 30, "precoReferencia", "10.001"),
                        Map.of("nome", "A", "duracaoMinutos", 30, "precoReferencia", "dez"))) {
            MockHttpServletResponse recusa = apoio.post(admin, "/v1/servicos", pedido);
            assertThat(recusa.getStatus()).as(pedido.toString()).isEqualTo(400);
            assertThat(apoio.codigo(recusa)).isEqualTo("VALIDACAO");
        }
    }

    @Test
    void inativoSomeDaListaDeQuemNaoEAdmin() throws Exception {
        long id = apoio.servico(admin, "Barba", 30, "35.00");
        String cliente = apoio.entrarComo("CLIENTE");

        assertThat(apoio.post(admin, "/v1/servicos/" + id + "/inativacao", null).getStatus())
                .isEqualTo(200);

        assertThat(ids(apoio.get(cliente, "/v1/servicos"))).doesNotContain(id);
        assertThat(ids(apoio.get(cliente, "/v1/servicos?incluirInativos=true"))).doesNotContain(id);
        assertThat(ids(apoio.get(admin, "/v1/servicos?incluirInativos=true"))).contains(id);

        apoio.post(admin, "/v1/servicos/" + id + "/reativacao", null);
        assertThat(ids(apoio.get(cliente, "/v1/servicos"))).contains(id);
    }

    private List<Long> ids(MockHttpServletResponse resposta) throws Exception {
        return apoio.corpo(resposta).valueStream().map(n -> n.get("id").asLong()).toList();
    }
}
