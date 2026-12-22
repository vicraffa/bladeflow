package com.bladeflow.cadastro;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Usuários com perfil, login e chamadas autenticadas para os testes do cadastro. */
public class ApoioDoCadastro {

    public static final String SENHA = "senha-segura-1";
    // Cada gerador de telefone tem o seu contador: o DDD de uma classe não pode se repetir em outro
    // gerador (ApoioDoCadastro, ApoioDeCadastro e os próprios de AutenticacaoIT, LimitesDeLoginIT,
    // RestricoesDoBancoIT e ExpirarCadastrosPendentesIT), senão os números colidem conforme a ordem
    // dos testes.
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();
    private static volatile String hashDaSenha;

    private final MockMvc mvc;
    private final JsonMapper json;
    private final JdbcTemplate jdbc;
    private final PasswordEncoder senhas;
    private final String prefixoTelefone;

    public ApoioDoCadastro(
            MockMvc mvc, JsonMapper json, JdbcTemplate jdbc, PasswordEncoder senhas, int area) {
        this.mvc = mvc;
        this.json = json;
        this.jdbc = jdbc;
        this.senhas = senhas;
        this.prefixoTelefone = "+55" + area + "9";
    }

    public String telefone() {
        return String.format("%s%08d", prefixoTelefone, SEQUENCIA.incrementAndGet());
    }

    private static String ip() {
        int n = SEQUENCIA.incrementAndGet();
        return "10.200." + (n / 256 % 256) + "." + (n % 256);
    }

    /** Conta confirmada, com senha, e os perfis informados. Retorna o id. */
    public long usuario(String telefone, String... perfis) {
        if (hashDaSenha == null) {
            hashDaSenha = senhas.encode(SENHA);
        }
        Long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, criado_em)
                        VALUES ('Pessoa de teste', ?, ?, true, now()) RETURNING id
                        """,
                        Long.class,
                        telefone,
                        hashDaSenha);
        for (String perfil : perfis) {
            jdbc.update(
                    "INSERT INTO usuario_perfil (usuario_id, perfil) VALUES (?, ?)", id, perfil);
        }
        return id;
    }

    /** Token de acesso (canal APP) de uma conta nova com os perfis. */
    public String entrarComo(String... perfis) throws Exception {
        String telefone = telefone();
        usuario(telefone, perfis);
        return token(telefone);
    }

    public String token(String telefone) throws Exception {
        MockHttpServletResponse resposta =
                enviar(
                        MockMvcRequestBuildersAcesso.post("/v1/auth/login"),
                        null,
                        Map.of("telefone", telefone, "senha", SENHA, "canal", "APP"));
        return corpo(resposta).get("tokenAcesso").asString();
    }

    public long idDoUsuario(String telefone) {
        return jdbc.queryForObject(
                "SELECT id FROM usuario WHERE telefone = ?", Long.class, telefone);
    }

    public MockHttpServletResponse get(String token, String rota) throws Exception {
        return enviar(MockMvcRequestBuildersAcesso.get(rota), token, null);
    }

    public MockHttpServletResponse post(String token, String rota, Object corpo) throws Exception {
        return enviar(MockMvcRequestBuildersAcesso.post(rota), token, corpo);
    }

    /** POST com {@code Idempotency-Key} (sem cabeçalho quando a chave é nula). */
    public MockHttpServletResponse enviarComChave(
            String token, String rota, Object corpo, String chave) throws Exception {
        MockHttpServletRequestBuilder pedido = MockMvcRequestBuildersAcesso.post(rota);
        if (chave != null) {
            pedido.header("Idempotency-Key", chave);
        }
        return enviar(pedido, token, corpo);
    }

    public MockHttpServletResponse put(String token, String rota, Object corpo) throws Exception {
        return enviar(MockMvcRequestBuildersAcesso.put(rota), token, corpo);
    }

    public MockHttpServletResponse delete(String token, String rota) throws Exception {
        return enviar(MockMvcRequestBuildersAcesso.delete(rota), token, null);
    }

    private MockHttpServletResponse enviar(
            MockHttpServletRequestBuilder pedido, String token, Object corpo) throws Exception {
        pedido.with(requisicao -> {
            requisicao.setRemoteAddr(ip());
            return requisicao;
        });
        if (token != null) {
            pedido.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (corpo != null) {
            pedido.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
        }
        return mvc.perform(pedido).andReturn().getResponse();
    }

    public JsonNode corpo(MockHttpServletResponse resposta) throws Exception {
        return json.readTree(resposta.getContentAsString());
    }

    public String codigo(MockHttpServletResponse resposta) throws Exception {
        return corpo(resposta).get("codigo").asString();
    }

    public int contar(String sql, Object... parametros) {
        return jdbc.queryForObject(sql, Integer.class, parametros);
    }

    // ------------------------------------------------------------ dados prontos

    public long unidade(String admin, String nome) throws Exception {
        MockHttpServletResponse resposta =
                post(
                        admin,
                        "/v1/unidades",
                        Map.of(
                                "nome",
                                nome,
                                "endereco",
                                "Rua de teste, 100",
                                "telefone",
                                "(11) 3333-4444",
                                "antecedenciaCancelamentoHoras",
                                2));
        return corpo(resposta).get("id").asLong();
    }

    public long servico(String admin, String nome, int duracao, String preco) throws Exception {
        MockHttpServletResponse resposta =
                post(
                        admin,
                        "/v1/servicos",
                        Map.of("nome", nome, "duracaoMinutos", duracao, "precoReferencia", preco));
        return corpo(resposta).get("id").asLong();
    }

    public long barbeiro(String admin, long unidadeId) throws Exception {
        MockHttpServletResponse resposta =
                post(
                        admin,
                        "/v1/barbeiros",
                        Map.of(
                                "nome",
                                "Barbeiro de teste",
                                "telefone",
                                telefone(),
                                "unidadeId",
                                unidadeId));
        return corpo(resposta).get("id").asLong();
    }

    /** Os construtores de requisição do MockMvc, com nome que não colide com os métodos acima. */
    private static final class MockMvcRequestBuildersAcesso {

        static MockHttpServletRequestBuilder get(String rota) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(rota);
        }

        static MockHttpServletRequestBuilder post(String rota) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(rota);
        }

        static MockHttpServletRequestBuilder put(String rota) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(rota);
        }

        static MockHttpServletRequestBuilder delete(String rota) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(rota);
        }
    }
}
