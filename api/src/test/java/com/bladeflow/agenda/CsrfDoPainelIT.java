package com.bladeflow.agenda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

/**
 * CSRF do painel (ADR-0015), regressão do bug visto no E2E: respostas autenticadas apagavam o
 * {@code XSRF-TOKEN} (o painel ficava sem token para o próximo POST e para a renovação) e um POST
 * com o cookie de sessão sem o cabeçalho {@code X-XSRF-TOKEN} era aceito.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CsrfDoPainelIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private CenarioDaAgenda.SessaoPainel admin;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 42);
        admin = cenario.painel("ADMIN");
    }

    @Test
    void respostaAutenticadaNaoApagaOXsrfToken() throws Exception {
        MockHttpServletResponse leitura =
                mvc.perform(get("/v1/me").cookie(admin.acesso(), admin.csrf()))
                        .andReturn()
                        .getResponse();
        MockHttpServletResponse escrita = criarServico(true);

        assertThat(leitura.getStatus()).isEqualTo(200);
        assertThat(escrita.getStatus()).isEqualTo(201);
        assertThat(leitura.getHeaders(HttpHeaders.SET_COOKIE))
                .noneMatch(c -> c.startsWith("XSRF-TOKEN="));
        assertThat(escrita.getHeaders(HttpHeaders.SET_COOKIE))
                .noneMatch(c -> c.startsWith("XSRF-TOKEN="));
        // O mesmo token continua valendo no POST seguinte.
        assertThat(criarServico(true).getStatus()).isEqualTo(201);
    }

    @Test
    void postComCookieDeSessaoSemCabecalhoERecusado() throws Exception {
        MockHttpServletResponse semCabecalho = criarServico(false);
        MockHttpServletResponse semCookieCsrf =
                mvc.perform(corpo(post("/v1/servicos").cookie(admin.acesso())))
                        .andReturn()
                        .getResponse();
        MockHttpServletResponse cabecalhoErrado =
                mvc.perform(
                                corpo(
                                        post("/v1/servicos")
                                                .cookie(admin.acesso(), admin.csrf())
                                                .header("X-XSRF-TOKEN", "outro")))
                        .andReturn()
                        .getResponse();

        assertThat(semCabecalho.getStatus()).isEqualTo(403);
        assertThat(cenario.apoio.codigo(semCabecalho)).isEqualTo("SEM_PERMISSAO");
        assertThat(semCookieCsrf.getStatus()).isEqualTo(403);
        assertThat(cabecalhoErrado.getStatus()).isEqualTo(403);
        assertThat(criarServico(true).getStatus()).isEqualTo(201);
    }

    private MockHttpServletResponse criarServico(boolean comCabecalho) throws Exception {
        Cookie csrf = admin.csrf();
        MockHttpServletRequestBuilder pedido = post("/v1/servicos").cookie(admin.acesso(), csrf);
        if (comCabecalho) {
            pedido = pedido.header("X-XSRF-TOKEN", csrf.getValue());
        }
        return mvc.perform(corpo(pedido)).andReturn().getResponse();
    }

    private MockHttpServletRequestBuilder corpo(MockHttpServletRequestBuilder pedido)
            throws Exception {
        return pedido.contentType(MediaType.APPLICATION_JSON)
                .content(
                        json.writeValueAsString(
                                Map.of(
                                        "nome",
                                        "Serviço CSRF " + System.nanoTime(),
                                        "duracaoMinutos",
                                        15,
                                        "precoReferencia",
                                        "10.00")));
    }
}
