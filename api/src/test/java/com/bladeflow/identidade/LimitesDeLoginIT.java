package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
import tools.jackson.databind.json.JsonMapper;

/** Limites de tentativa de login, checados antes do Argon2 (P31, ADR-0016). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
class LimitesDeLoginIT {

    private static final String SENHA = "senha-segura-1";
    private static final AtomicInteger SEQUENCIA = new AtomicInteger(5000);

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired JsonMapper json;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
    }

    @Test
    void deveBloquearOTelefoneDepoisDe5FalhasMesmoComASenhaCerta() throws Exception {
        String telefone = cliente();
        for (int i = 0; i < 5; i++) {
            assertThat(login(telefone, "errada", ipNovo()).getStatus()).isEqualTo(401);
        }

        MockHttpServletResponse bloqueado = login(telefone, SENHA, ipNovo());

        assertThat(bloqueado.getStatus()).isEqualTo(429);
        assertThat(json.readTree(bloqueado.getContentAsString()).get("codigo").asString())
                .isEqualTo("LIMITE_TENTATIVAS");
        assertThat(Long.parseLong(bloqueado.getHeader(HttpHeaders.RETRY_AFTER)))
                .isBetween(1L, 15 * 60L);
    }

    @Test
    void deveLiberarOTelefone15MinutosDepois() throws Exception {
        String telefone = cliente();
        for (int i = 0; i < 5; i++) {
            login(telefone, "errada", ipNovo());
        }

        relogio.avancar(Duration.ofMinutes(15));

        assertThat(login(telefone, SENHA, ipNovo()).getStatus()).isEqualTo(200);
    }

    @Test
    void deveBloquearTelefoneInexistenteDoMesmoJeito() throws Exception {
        String inexistente = proximoTelefone();
        for (int i = 0; i < 5; i++) {
            assertThat(login(inexistente, SENHA, ipNovo()).getStatus()).isEqualTo(401);
        }

        assertThat(login(inexistente, SENHA, ipNovo()).getStatus()).isEqualTo(429);
    }

    @Test
    void loginCertoNaoGastaTentativas() throws Exception {
        String telefone = cliente();
        for (int i = 0; i < 8; i++) {
            assertThat(login(telefone, SENHA, ipNovo()).getStatus()).isEqualTo(200);
        }
    }

    @Test
    void deveLimitarO21oLoginDoMesmoIpNoMesmoMinuto() throws Exception {
        String ip = ipNovo();
        for (int i = 0; i < 20; i++) {
            assertThat(login(proximoTelefone(), SENHA, ip).getStatus()).isEqualTo(401);
        }

        MockHttpServletResponse limitado = login(proximoTelefone(), SENHA, ip);

        assertThat(limitado.getStatus()).isEqualTo(429);
        assertThat(login(proximoTelefone(), SENHA, ipNovo()).getStatus()).isEqualTo(401);
    }

    @Test
    void naoDeveGuardarTelefoneNemIpEmClaroNosContadores() throws Exception {
        String telefone = cliente();
        String ip = ipNovo();
        login(telefone, "errada", ip);

        List<String> chaves =
                jdbc.queryForList("SELECT id FROM bucket4j WHERE id LIKE 'login-%'", String.class);
        assertThat(chaves).isNotEmpty();
        assertThat(chaves).noneMatch(chave -> chave.contains(telefone) || chave.contains(ip));
        assertThat(chaves).allMatch(chave -> chave.matches("^login-(ip|telefone):[0-9a-f]{64}$"));
    }

    private String proximoTelefone() {
        return String.format("+55319%08d", SEQUENCIA.incrementAndGet());
    }

    private static String ipNovo() {
        int n = SEQUENCIA.incrementAndGet();
        return "172.20." + (n / 256 % 256) + "." + (n % 256);
    }

    private String cliente() {
        String telefone = proximoTelefone();
        Long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, criado_em)
                        VALUES ('Pessoa de teste', ?, ?, true, now()) RETURNING id
                        """,
                        Long.class,
                        telefone,
                        senhas.encode(SENHA));
        jdbc.update("INSERT INTO usuario_perfil (usuario_id, perfil) VALUES (?, 'CLIENTE')", id);
        return telefone;
    }

    private MockHttpServletResponse login(String telefone, String senha, String ip)
            throws Exception {
        String corpo =
                json.writeValueAsString(
                        Map.of("telefone", telefone, "senha", senha, "canal", "APP"));
        return mvc.perform(
                        post("/v1/auth/login")
                                .with(requisicao -> {
                                    requisicao.setRemoteAddr(ip);
                                    return requisicao;
                                })
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(corpo))
                .andReturn()
                .getResponse();
    }
}
