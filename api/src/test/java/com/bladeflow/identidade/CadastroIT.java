package com.bladeflow.identidade;

import static com.bladeflow.identidade.ApoioDeCadastro.VERSAO_TERMOS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.time.Duration;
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

/** Cadastro pelo app com código SMS (SPEC 3.2, P19, P32, ADR-0017). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class CadastroIT {

    private static final String SENHA = "senha-segura-1";
    private static final String RESPOSTA_NEUTRA =
            "Se o número puder ser cadastrado, enviamos um código por SMS.";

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
        apoio = new ApoioDeCadastro(mvc, json, jdbc, 41);
    }

    @Test
    void deveCadastrarConfirmarComOCodigoEEntrar() throws Exception {
        String versao =
                apoio.corpo(mvc.perform(get("/v1/config/termos")).andReturn().getResponse())
                        .get("versao")
                        .asString();
        String telefone = apoio.telefone();

        MockHttpServletResponse pedido = apoio.cadastrar(telefone, SENHA, versao, apoio.ip());
        assertThat(pedido.getStatus()).isEqualTo(202);
        assertThat(apoio.corpo(pedido).get("mensagem").asString()).isEqualTo(RESPOSTA_NEUTRA);
        assertThat(canal.mensagens(telefone).getFirst())
                .matches(
                        "BladeFlow: seu código é \\d{6}\\. Vale por 5 minutos\\. Não compartilhe\\.");
        assertThat(apoio.login(telefone, SENHA).getStatus()).isEqualTo(401);

        MockHttpServletResponse confirmacao =
                apoio.confirmarCadastro(telefone, canal.codigo(telefone));

        assertThat(confirmacao.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(confirmacao).get("tokenAcesso").asString()).isNotBlank();
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM usuario u
                                JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = 'CLIENTE'
                                JOIN cliente c ON c.usuario_id = u.id
                                JOIN aceite_termos a ON a.usuario_id = u.id AND a.versao = ?
                                WHERE u.telefone = ? AND u.telefone_verificado
                                """,
                                VERSAO_TERMOS,
                                telefone))
                .isEqualTo(1);
        assertThat(apoio.login(telefone, SENHA).getStatus()).isEqualTo(200);
    }

    @Test
    void numeroComContaRecebeAMesmaRespostaEUmSmsDeOrientacao() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, senhas.encode(SENHA), true, "CLIENTE");

        MockHttpServletResponse pedido =
                apoio.cadastrar(telefone, "outra-senha-1", VERSAO_TERMOS, apoio.ip());

        assertThat(pedido.getStatus()).isEqualTo(202);
        assertThat(apoio.corpo(pedido).get("mensagem").asString()).isEqualTo(RESPOSTA_NEUTRA);
        assertThat(canal.mensagens(telefone)).singleElement().asString().contains("já tem conta");
        assertThat(canal.ultimoCodigo(telefone)).isEmpty();
        assertThat(apoio.contar("SELECT count(*) FROM usuario WHERE telefone = ?", telefone))
                .isEqualTo(1);
    }

    @Test
    void clienteDaRecepcaoTambemRecebeOrientacao() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, null, false, "CLIENTE");

        assertThat(apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip()).getStatus())
                .isEqualTo(202);

        assertThat(canal.mensagens(telefone))
                .singleElement()
                .asString()
                .contains("Esqueci minha senha");
    }

    @Test
    void cincoErrosBloqueiamONumeroMesmoQueOCodigoCertoVenhaDepois() throws Exception {
        String telefone = apoio.telefone();
        apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());
        String certo = canal.codigo(telefone);
        String errado = certo.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse recusa = apoio.confirmarCadastro(telefone, errado);
            assertThat(recusa.getStatus()).isEqualTo(422);
            assertThat(apoio.codigoDoErro(recusa)).isEqualTo("CODIGO_INVALIDO");
        }

        MockHttpServletResponse bloqueio = apoio.confirmarCadastro(telefone, certo);
        assertThat(bloqueio.getStatus()).isEqualTo(429);
        assertThat(apoio.codigoDoErro(bloqueio)).isEqualTo("LIMITE_TENTATIVAS");
    }

    @Test
    void codigoVencidoNaoConfirma() throws Exception {
        String telefone = apoio.telefone();
        apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());

        relogio.avancar(Duration.ofMinutes(5).plusSeconds(1));

        assertThat(apoio.confirmarCadastro(telefone, canal.codigo(telefone)).getStatus())
                .isEqualTo(422);
    }

    @Test
    void codigoUsadoNaoServeDeNovo() throws Exception {
        String telefone = apoio.telefone();
        apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());
        String codigo = canal.codigo(telefone);

        assertThat(apoio.confirmarCadastro(telefone, codigo).getStatus()).isEqualTo(200);
        assertThat(apoio.confirmarCadastro(telefone, codigo).getStatus()).isEqualTo(422);
    }

    @Test
    void codigoNovoInvalidaOAnteriorEValeONomeESenhaMaisRecentes() throws Exception {
        String telefone = apoio.telefone();
        apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, apoio.ip());
        String primeiro = canal.codigo(telefone);
        relogio.avancar(Duration.ofSeconds(61));
        apoio.cadastrar(telefone, "senha-nova-22", VERSAO_TERMOS, apoio.ip());
        String segundo = canal.codigo(telefone);

        if (!primeiro.equals(segundo)) {
            assertThat(apoio.confirmarCadastro(telefone, primeiro).getStatus()).isEqualTo(422);
        }
        assertThat(apoio.confirmarCadastro(telefone, segundo).getStatus()).isEqualTo(200);
        assertThat(apoio.contar("SELECT count(*) FROM usuario WHERE telefone = ?", telefone))
                .isEqualTo(1);
        assertThat(apoio.login(telefone, "senha-nova-22").getStatus()).isEqualTo(200);
    }

    @Test
    void termosDesatualizadosSaoRecusadosSemEnviar() throws Exception {
        String telefone = apoio.telefone();

        MockHttpServletResponse recusa = apoio.cadastrar(telefone, SENHA, "2020-01", apoio.ip());

        assertThat(recusa.getStatus()).isEqualTo(422);
        assertThat(apoio.codigoDoErro(recusa)).isEqualTo("TERMOS_DESATUALIZADOS");
        assertThat(canal.mensagens(telefone)).isEmpty();
    }

    @Test
    void senhaCurtaERecusada() throws Exception {
        MockHttpServletResponse recusa =
                apoio.cadastrar(apoio.telefone(), "curta", VERSAO_TERMOS, apoio.ip());

        assertThat(recusa.getStatus()).isEqualTo(400);
        assertThat(apoio.codigoDoErro(recusa)).isEqualTo("VALIDACAO");
    }

    @Test
    void canalDesligadoResponde503SemGravarNemGastarLimites() throws Exception {
        String telefone = apoio.telefone();
        String ip = apoio.ip();
        canal.desligar();

        MockHttpServletResponse recusa = apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, ip);

        assertThat(recusa.getStatus()).isEqualTo(503);
        assertThat(apoio.codigoDoErro(recusa)).isEqualTo("ENVIO_INDISPONIVEL");
        assertThat(apoio.contar("SELECT count(*) FROM usuario WHERE telefone = ?", telefone))
                .isZero();

        canal.reiniciar();
        assertThat(apoio.cadastrar(telefone, SENHA, VERSAO_TERMOS, ip).getStatus()).isEqualTo(202);
    }
}
