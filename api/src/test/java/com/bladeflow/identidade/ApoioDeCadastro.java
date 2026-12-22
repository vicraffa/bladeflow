package com.bladeflow.identidade;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Chamadas e dados de apoio dos testes de cadastro, recuperação e limites de envio. */
class ApoioDeCadastro {

    static final String VERSAO_TERMOS = "2026-12";
    // Cada gerador de telefone tem o seu contador: o DDD de uma classe não pode se repetir em outro
    // gerador (ApoioDoCadastro, ApoioDeCadastro e os próprios de AutenticacaoIT, LimitesDeLoginIT,
    // RestricoesDoBancoIT e ExpirarCadastrosPendentesIT), senão os números colidem conforme a ordem
    // dos testes.
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    private final MockMvc mvc;
    private final JsonMapper json;
    private final JdbcTemplate jdbc;
    private final String prefixoTelefone;
    private final String prefixoIp;

    ApoioDeCadastro(MockMvc mvc, JsonMapper json, JdbcTemplate jdbc, int area) {
        this.mvc = mvc;
        this.json = json;
        this.jdbc = jdbc;
        this.prefixoTelefone = "+55" + area + "9";
        this.prefixoIp = "10." + (area % 256) + ".";
    }

    String telefone() {
        return String.format("%s%08d", prefixoTelefone, SEQUENCIA.incrementAndGet());
    }

    String ip() {
        int n = SEQUENCIA.incrementAndGet();
        return prefixoIp + (n / 256 % 256) + "." + (n % 256);
    }

    MockHttpServletResponse cadastrar(String telefone, String senha, String versao, String ip)
            throws Exception {
        return enviar(
                "/v1/auth/cadastro",
                Map.of(
                        "nome", "Pessoa de teste",
                        "telefone", telefone,
                        "senha", senha,
                        "versaoTermos", versao),
                ip);
    }

    MockHttpServletResponse confirmarCadastro(String telefone, String codigo) throws Exception {
        return confirmarCadastro(telefone, codigo, ip());
    }

    MockHttpServletResponse confirmarCadastro(String telefone, String codigo, String ip)
            throws Exception {
        return enviar(
                "/v1/auth/cadastro/confirmacao",
                Map.of("telefone", telefone, "codigo", codigo),
                ip);
    }

    MockHttpServletResponse recuperar(String telefone, String ip) throws Exception {
        return enviar("/v1/auth/recuperacao", Map.of("telefone", telefone), ip);
    }

    MockHttpServletResponse redefinir(
            String telefone, String codigo, String novaSenha, String canal) throws Exception {
        return redefinir(telefone, codigo, novaSenha, canal, ip());
    }

    MockHttpServletResponse redefinir(
            String telefone, String codigo, String novaSenha, String canal, String ip)
            throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("telefone", telefone);
        corpo.put("codigo", codigo);
        corpo.put("novaSenha", novaSenha);
        corpo.put("canal", canal);
        return enviar("/v1/auth/recuperacao/confirmacao", corpo, ip);
    }

    MockHttpServletResponse login(String telefone, String senha) throws Exception {
        return enviar(
                "/v1/auth/login",
                Map.of("telefone", telefone, "senha", senha, "canal", "APP"),
                ip());
    }

    MockHttpServletResponse enviar(String rota, Map<String, ?> corpo, String ip) throws Exception {
        return mvc.perform(
                        post(rota)
                                .with(requisicao -> {
                                    requisicao.setRemoteAddr(ip);
                                    return requisicao;
                                })
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(corpo)))
                .andReturn()
                .getResponse();
    }

    JsonNode corpo(MockHttpServletResponse resposta) throws Exception {
        return json.readTree(resposta.getContentAsString());
    }

    String codigoDoErro(MockHttpServletResponse resposta) throws Exception {
        return corpo(resposta).get("codigo").asString();
    }

    /** Conta já confirmada (ou da recepção, sem senha) com os perfis informados. */
    long usuario(String telefone, String senhaHash, boolean verificado, String... perfis) {
        Long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, criado_em)
                        VALUES ('Pessoa de teste', ?, ?, ?, now()) RETURNING id
                        """,
                        Long.class,
                        telefone,
                        senhaHash,
                        verificado);
        for (String perfil : perfis) {
            jdbc.update(
                    "INSERT INTO usuario_perfil (usuario_id, perfil) VALUES (?, ?)", id, perfil);
        }
        return id;
    }

    int contar(String sql, Object... parametros) {
        return jdbc.queryForObject(sql, Integer.class, parametros);
    }
}
