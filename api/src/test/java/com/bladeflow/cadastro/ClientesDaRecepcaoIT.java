package com.bladeflow.cadastro;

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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Cadastro rápido e busca de clientes pela recepção (P13, P34). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class ClientesDaRecepcaoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    private ApoioDoCadastro apoio;
    private String atendente;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        canal.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 24);
        atendente = apoio.entrarComo("ATENDENTE");
    }

    @Test
    void cadastroRapidoCriaContaSemSenhaEOClienteEntraPelaRecuperacao() throws Exception {
        String telefone = apoio.telefone();

        MockHttpServletResponse criado = cadastrar("João da Recepção", telefone);

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = apoio.corpo(criado);
        assertThat(corpo.get("contaExistente").asBoolean()).isFalse();
        assertThat(corpo.get("cliente").get("telefone").asString()).isEqualTo(telefone);
        assertThat(
                        apoio.contar(
                                "SELECT count(*) FROM usuario WHERE telefone = ? AND senha_hash IS NULL",
                                telefone))
                .isEqualTo(1);

        apoio.post(null, "/v1/auth/recuperacao", Map.of("telefone", telefone));
        MockHttpServletResponse entrou =
                apoio.post(
                        null,
                        "/v1/auth/recuperacao/confirmacao",
                        Map.of(
                                "telefone",
                                telefone,
                                "codigo",
                                canal.codigo(telefone),
                                "novaSenha",
                                "senha-do-cliente",
                                "canal",
                                "APP"));
        assertThat(entrou.getStatus()).isEqualTo(200);
    }

    @Test
    void telefoneComContaReaproveitaAContaEOCliente() throws Exception {
        String telefone = apoio.telefone();
        long primeiro = apoio.corpo(cadastrar("Maria", telefone)).get("cliente").get("id").asLong();

        MockHttpServletResponse repetido = cadastrar("Outro nome", telefone);

        assertThat(repetido.getStatus()).isEqualTo(201);
        assertThat(apoio.corpo(repetido).get("contaExistente").asBoolean()).isTrue();
        assertThat(apoio.corpo(repetido).get("cliente").get("id").asLong()).isEqualTo(primeiro);
        assertThat(apoio.corpo(repetido).get("cliente").get("nome").asString()).isEqualTo("Maria");
        assertThat(
                        apoio.contar(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'cliente' AND entidade_id = ?",
                                primeiro))
                .isEqualTo(1);
    }

    @Test
    void buscaPorNomeSemAcentoEPorTelefone() throws Exception {
        String telefone = apoio.telefone();
        cadastrar("Joaquim Conceição Único", telefone);

        JsonNode porNome = apoio.corpo(apoio.get(atendente, "/v1/clientes?busca=conceicao unico"));
        JsonNode porTelefone =
                apoio.corpo(apoio.get(atendente, "/v1/clientes?busca=" + telefone.substring(5)));
        MockHttpServletResponse curta = apoio.get(atendente, "/v1/clientes?busca=jo");
        JsonNode comCuringa = apoio.corpo(apoio.get(atendente, "/v1/clientes?busca=%25%25%25"));

        assertThat(porNome.get("total").asLong()).isEqualTo(1);
        assertThat(porNome.get("itens").get(0).get("nome").asString())
                .isEqualTo("Joaquim Conceição Único");
        assertThat(porTelefone.get("itens").valueStream().map(c -> c.get("telefone").asString()))
                .contains(telefone);
        assertThat(curta.getStatus()).isEqualTo(400);
        assertThat(comCuringa.get("total").asLong()).isZero();
    }

    @Test
    void clienteNaoCadastraNemBusca() throws Exception {
        String cliente = apoio.entrarComo("CLIENTE");

        assertThat(
                        apoio.post(
                                        cliente,
                                        "/v1/clientes",
                                        Map.of("nome", "X", "telefone", apoio.telefone()))
                                .getStatus())
                .isEqualTo(403);
        assertThat(apoio.get(cliente, "/v1/clientes?busca=Pessoa").getStatus()).isEqualTo(403);
    }

    private MockHttpServletResponse cadastrar(String nome, String telefone) throws Exception {
        return apoio.post(atendente, "/v1/clientes", Map.of("nome", nome, "telefone", telefone));
    }
}
