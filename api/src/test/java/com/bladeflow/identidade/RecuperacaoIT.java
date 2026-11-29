package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** "Esqueci minha senha" por código SMS (SPEC 3.2, SPEC 7, ADR-0017). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class RecuperacaoIT {

    private static final String SENHA = "senha-segura-1";
    private static final String NOVA = "senha-nova-123";
    private static final String RESPOSTA_NEUTRA =
            "Se o número estiver cadastrado, enviamos um código.";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    private ApoioDeCadastro apoio;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        canal.reiniciar();
        apoio = new ApoioDeCadastro(mvc, json, jdbc, 51);
    }

    @Test
    void clienteDaRecepcaoDefineASenhaPeloCodigoEEntra() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, null, false, "CLIENTE");

        MockHttpServletResponse pedido = apoio.recuperar(telefone, apoio.ip());
        assertThat(pedido.getStatus()).isEqualTo(202);
        assertThat(apoio.corpo(pedido).get("mensagem").asString()).isEqualTo(RESPOSTA_NEUTRA);

        MockHttpServletResponse redefinicao =
                apoio.redefinir(telefone, canal.codigo(telefone), NOVA, "APP");

        assertThat(redefinicao.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(redefinicao).get("tokenAcesso").asString()).isNotBlank();
        assertThat(
                        apoio.contar(
                                "SELECT count(*) FROM usuario WHERE id = ? AND telefone_verificado",
                                id))
                .isEqualTo(1);
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM auditoria
                                WHERE entidade = 'usuario' AND entidade_id = ? AND acao = 'SENHA_REDEFINIDA'
                                """,
                                id))
                .isEqualTo(1);
        assertThat(apoio.login(telefone, NOVA).getStatus()).isEqualTo(200);
    }

    @Test
    void redefinirEncerraAsOutrasSessoes() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, senhas.encode(SENHA), true, "CLIENTE");
        String renovacaoAntiga =
                apoio.corpo(apoio.login(telefone, SENHA)).get("tokenRenovacao").asString();

        apoio.recuperar(telefone, apoio.ip());
        assertThat(apoio.redefinir(telefone, canal.codigo(telefone), NOVA, "APP").getStatus())
                .isEqualTo(200);

        MockHttpServletResponse renovacao =
                apoio.enviar(
                        "/v1/auth/renovacao",
                        Map.of("tokenRenovacao", renovacaoAntiga),
                        apoio.ip());
        assertThat(renovacao.getStatus()).isEqualTo(401);
        assertThat(apoio.login(telefone, SENHA).getStatus()).isEqualTo(401);
    }

    @Test
    void numeroSemContaRecebeAMesmaRespostaENenhumSms() throws Exception {
        String telefone = apoio.telefone();

        MockHttpServletResponse pedido = apoio.recuperar(telefone, apoio.ip());

        assertThat(pedido.getStatus()).isEqualTo(202);
        assertThat(apoio.corpo(pedido).get("mensagem").asString()).isEqualTo(RESPOSTA_NEUTRA);
        assertThat(canal.mensagens(telefone)).isEmpty();
        assertThat(apoio.redefinir(telefone, "123456", NOVA, "APP").getStatus()).isEqualTo(422);
    }

    @Test
    void contaDesativadaNaoRecebeCodigo() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, senhas.encode(SENHA), true, "CLIENTE");
        jdbc.update("UPDATE usuario SET ativo = false WHERE id = ?", id);

        assertThat(apoio.recuperar(telefone, apoio.ip()).getStatus()).isEqualTo(202);

        assertThat(canal.mensagens(telefone)).isEmpty();
    }

    @Test
    void equipePeloPainelRecebeOsCookies() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, senhas.encode(SENHA), true, "ATENDENTE");
        apoio.recuperar(telefone, apoio.ip());

        MockHttpServletResponse redefinicao =
                apoio.redefinir(telefone, canal.codigo(telefone), NOVA, "PAINEL");

        assertThat(redefinicao.getStatus()).isEqualTo(204);
        assertThat(redefinicao.getHeaders(HttpHeaders.SET_COOKIE))
                .anyMatch(cookie -> cookie.startsWith("bf_acesso="))
                .anyMatch(cookie -> cookie.startsWith("bf_renovacao="))
                .anyMatch(cookie -> cookie.startsWith("XSRF-TOKEN="));
    }
}
