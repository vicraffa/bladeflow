package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sessão de ponta a ponta (P18, ADR-0013, ADR-0015), com PostgreSQL real e relógio controlado. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
class AutenticacaoIT {

    private static final String SENHA = "senha-segura-1";
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired JsonMapper json;

    private String hashDaSenha;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        if (hashDaSenha == null) {
            hashDaSenha = senhas.encode(SENHA);
        }
    }

    // ------------------------------------------------------------------------- login

    @Test
    void deveEntrarPeloAppERecebeOsTokens() throws Exception {
        String telefone = cliente();

        MockHttpServletResponse resposta = login(telefone, SENHA, "APP");

        assertThat(resposta.getStatus()).isEqualTo(200);
        JsonNode corpo = corpo(resposta);
        assertThat(corpo.get("tokenAcesso").asString()).isNotBlank();
        assertThat(corpo.get("tokenRenovacao").asString()).isNotBlank();
        assertThat(Instant.parse(corpo.get("acessoExpiraEm").asString()))
                .isEqualTo(RelogioDeTeste.INICIO.plus(Duration.ofMinutes(15)));
        assertThat(Instant.parse(corpo.get("renovacaoExpiraEm").asString()))
                .isEqualTo(RelogioDeTeste.INICIO.plus(Duration.ofDays(30)));
    }

    @Test
    void deveEntrarPeloPainelComCookiesSeguros() throws Exception {
        String telefone = usuario(SENHA, true, true, "ATENDENTE");

        MockHttpServletResponse resposta = login(telefone, SENHA, "PAINEL");

        assertThat(resposta.getStatus()).isEqualTo(204);
        assertThat(resposta.getContentAsString()).isEmpty();
        String acesso = setCookie(resposta, "bf_acesso");
        assertThat(acesso)
                .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/v1;", "Max-Age=900");
        String renovacao = setCookie(resposta, "bf_renovacao");
        assertThat(renovacao)
                .contains(
                        "HttpOnly", "Secure", "SameSite=Strict", "Path=/v1/auth", "Max-Age=43200");
        // Gravado como cabeçalho Set-Cookie, igual aos outros: é o que chega ao navegador real.
        String csrf = setCookie(resposta, "XSRF-TOKEN");
        assertThat(csrf)
                .contains("Secure", "SameSite=Strict", "Path=/;")
                .doesNotContain("HttpOnly");
    }

    @Test
    void deveAceitarTelefoneComMascara() throws Exception {
        String telefone = cliente(); // +55 21 9XXXX-XXXX
        String comMascara =
                "("
                        + telefone.substring(3, 5)
                        + ") "
                        + telefone.substring(5, 10)
                        + "-"
                        + telefone.substring(10);

        assertThat(login(comMascara, SENHA, "APP").getStatus()).isEqualTo(200);
    }

    @Test
    void deveResponderIgualParaQualquerFalhaDeLogin() throws Exception {
        String inexistente = proximoTelefone();
        String comSenhaErrada = cliente();
        String inativo = usuario(SENHA, false, true, "CLIENTE");
        String semSenha = usuario(null, true, true, "CLIENTE");

        List<MockHttpServletResponse> respostas =
                List.of(
                        login(inexistente, SENHA, "APP"),
                        login(comSenhaErrada, "outra-senha", "APP"),
                        login(inativo, SENHA, "APP"),
                        login(semSenha, SENHA, "APP"));

        String primeira = respostas.getFirst().getContentAsString();
        for (MockHttpServletResponse resposta : respostas) {
            assertThat(resposta.getStatus()).isEqualTo(401);
            assertThat(resposta.getContentAsString()).isEqualTo(primeira);
        }
        assertThat(corpo(respostas.getFirst()).get("codigo").asString())
                .isEqualTo("CREDENCIAIS_INVALIDAS");
    }

    @Test
    void deveRecusarTelefoneForaDoBrasil() throws Exception {
        MockHttpServletResponse resposta = login("+14155550100", SENHA, "APP");

        assertThat(resposta.getStatus()).isEqualTo(400);
        assertThat(corpo(resposta).get("codigo").asString()).isEqualTo("VALIDACAO");
    }

    // ------------------------------------------------------------------------- /v1/me

    @Test
    void deveConsultarMinhaContaComBearer() throws Exception {
        String telefone = cliente();
        String acesso = corpo(login(telefone, SENHA, "APP")).get("tokenAcesso").asString();

        MockHttpServletResponse resposta = me(acesso);

        assertThat(resposta.getStatus()).isEqualTo(200);
        JsonNode corpo = corpo(resposta);
        assertThat(corpo.get("nome").asString()).isEqualTo("Pessoa de teste");
        assertThat(corpo.get("perfis").toString()).isEqualTo("[\"CLIENTE\"]");
    }

    @Test
    void deveConsultarMinhaContaComCookieDoPainel() throws Exception {
        String telefone = usuario(SENHA, true, true, "ADMIN", "ATENDENTE");
        Cookie acesso = cookie(login(telefone, SENHA, "PAINEL"), "bf_acesso");

        MockHttpServletResponse resposta =
                mvc.perform(get("/v1/me").cookie(acesso)).andReturn().getResponse();

        assertThat(resposta.getStatus()).isEqualTo(200);
        assertThat(corpo(resposta).get("perfis").toString()).isEqualTo("[\"ADMIN\",\"ATENDENTE\"]");
    }

    @Test
    void deveResponderNaoAutenticadoSemSessao() throws Exception {
        MockHttpServletResponse resposta = mvc.perform(get("/v1/me")).andReturn().getResponse();

        assertThat(resposta.getStatus()).isEqualTo(401);
        assertThat(corpo(resposta).get("codigo").asString()).isEqualTo("NAO_AUTENTICADO");
    }

    @Test
    void deveRecusarTokenDeAcessoVencido() throws Exception {
        String acesso = corpo(login(cliente(), SENHA, "APP")).get("tokenAcesso").asString();

        relogio.avancar(Duration.ofMinutes(16));

        assertThat(me(acesso).getStatus()).isEqualTo(401);
    }

    // ------------------------------------------------------------------------- renovação

    @Test
    void deveRenovarComRotacao() throws Exception {
        String primeiro = tokenRenovacao(login(cliente(), SENHA, "APP"));

        MockHttpServletResponse resposta = renovarApp(primeiro);

        assertThat(resposta.getStatus()).isEqualTo(200);
        String segundo = tokenRenovacao(resposta);
        assertThat(segundo).isNotEqualTo(primeiro);
        assertThat(renovarApp(segundo).getStatus()).isEqualTo(200);
    }

    @Test
    void deveTolerarReusoDentroDe30Segundos() throws Exception {
        String primeiro = tokenRenovacao(login(cliente(), SENHA, "APP"));
        String segundo = tokenRenovacao(renovarApp(primeiro));

        relogio.avancar(Duration.ofSeconds(10));

        assertThat(renovarApp(primeiro).getStatus()).isEqualTo(200);
        assertThat(renovarApp(segundo).getStatus()).isEqualTo(200);
    }

    @Test
    void deveRevogarASessaoNoReusoDepoisDe30Segundos() throws Exception {
        String primeiro = tokenRenovacao(login(cliente(), SENHA, "APP"));
        String segundo = tokenRenovacao(renovarApp(primeiro));

        relogio.avancar(Duration.ofSeconds(31));

        MockHttpServletResponse reuso = renovarApp(primeiro);
        assertThat(reuso.getStatus()).isEqualTo(401);
        assertThat(corpo(reuso).get("codigo").asString()).isEqualTo("SESSAO_INVALIDA");
        assertThat(renovarApp(segundo).getStatus()).isEqualTo(401);
    }

    @Test
    void deveRenovarEmParaleloSemDerrubarASessao() throws Exception {
        String primeiro = tokenRenovacao(login(cliente(), SENHA, "APP"));
        CountDownLatch largada = new CountDownLatch(1);
        Callable<MockHttpServletResponse> renovacao =
                () -> {
                    largada.await();
                    return renovarApp(primeiro);
                };

        List<MockHttpServletResponse> respostas;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<MockHttpServletResponse> a = executor.submit(renovacao);
            Future<MockHttpServletResponse> b = executor.submit(renovacao);
            largada.countDown();
            respostas = List.of(a.get(), b.get());
        }

        for (MockHttpServletResponse resposta : respostas) {
            assertThat(resposta.getStatus()).isEqualTo(200);
            assertThat(renovarApp(tokenRenovacao(resposta)).getStatus()).isEqualTo(200);
        }
    }

    @Test
    void deveDeslizarASessaoDoAppA30DiasDeCadaRenovacao() throws Exception {
        String token = tokenRenovacao(login(cliente(), SENHA, "APP"));

        relogio.avancar(Duration.ofDays(29));
        MockHttpServletResponse primeira = renovarApp(token);
        assertThat(primeira.getStatus()).isEqualTo(200);
        assertThat(Instant.parse(corpo(primeira).get("renovacaoExpiraEm").asString()))
                .isEqualTo(relogio.instant().plus(Duration.ofDays(30)));

        relogio.avancar(Duration.ofDays(29));
        assertThat(renovarApp(tokenRenovacao(primeira)).getStatus()).isEqualTo(200);
    }

    @Test
    void deveEncerrarASessaoDoPainel12HorasDepoisDoLoginMesmoRenovando() throws Exception {
        String telefone = usuario(SENHA, true, true, "ATENDENTE");
        MockHttpServletResponse login = login(telefone, SENHA, "PAINEL");

        relogio.avancar(Duration.ofHours(11));
        MockHttpServletResponse renovada = renovarPainel(login, login, true);
        assertThat(renovada.getStatus()).isEqualTo(204);
        assertThat(setCookie(renovada, "bf_renovacao")).contains("Max-Age=3600");

        relogio.avancar(Duration.ofHours(2));
        assertThat(renovarPainel(renovada, login, true).getStatus()).isEqualTo(401);
    }

    @Test
    void deveExigirCsrfNaRenovacaoDoPainel() throws Exception {
        String telefone = usuario(SENHA, true, true, "ATENDENTE");
        MockHttpServletResponse login = login(telefone, SENHA, "PAINEL");

        MockHttpServletResponse semCsrf = renovarPainel(login, login, false);
        assertThat(semCsrf.getStatus()).isEqualTo(403);
        assertThat(corpo(semCsrf).get("codigo").asString()).isEqualTo("SEM_PERMISSAO");

        assertThat(renovarPainel(login, login, true).getStatus()).isEqualTo(204);
    }

    // ------------------------------------------------------------------------- logout

    @Test
    void deveSairEEncerrarASessao() throws Exception {
        MockHttpServletResponse login = login(cliente(), SENHA, "APP");
        String acesso = corpo(login).get("tokenAcesso").asString();

        assertThat(logout(acesso).getStatus()).isEqualTo(204);
        assertThat(renovarApp(tokenRenovacao(login)).getStatus()).isEqualTo(401);
        assertThat(logout(acesso).getStatus()).isEqualTo(204);
    }

    // ------------------------------------------------------------------------- apoio

    /** Cada login vem de um IP diferente: os testes não esgotam o limite por IP uns dos outros. */
    private static RequestPostProcessor ipUnico() {
        int n = SEQUENCIA.incrementAndGet();
        return requisicao -> {
            requisicao.setRemoteAddr(
                    "10." + (n / 65536 % 256) + "." + (n / 256 % 256) + "." + (n % 256));
            return requisicao;
        };
    }

    private String proximoTelefone() {
        return String.format("+55219%08d", SEQUENCIA.incrementAndGet());
    }

    private String cliente() {
        return usuario(SENHA, true, true, "CLIENTE");
    }

    private String usuario(String senha, boolean ativo, boolean verificado, String... perfis) {
        String telefone = proximoTelefone();
        Long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, ativo, criado_em)
                        VALUES ('Pessoa de teste', ?, ?, ?, ?, now()) RETURNING id
                        """,
                        Long.class,
                        telefone,
                        senha == null ? null : hashDaSenha,
                        verificado,
                        ativo);
        for (String perfil : perfis) {
            jdbc.update(
                    "INSERT INTO usuario_perfil (usuario_id, perfil) VALUES (?, ?)", id, perfil);
        }
        return telefone;
    }

    private MockHttpServletResponse login(String telefone, String senha, String canal)
            throws Exception {
        String corpo =
                json.writeValueAsString(
                        java.util.Map.of("telefone", telefone, "senha", senha, "canal", canal));
        return mvc.perform(
                        post("/v1/auth/login")
                                .with(ipUnico())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(corpo))
                .andReturn()
                .getResponse();
    }

    private MockHttpServletResponse renovarApp(String tokenRenovacao) throws Exception {
        String corpo = json.writeValueAsString(java.util.Map.of("tokenRenovacao", tokenRenovacao));
        return mvc.perform(
                        post("/v1/auth/renovacao")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(corpo))
                .andReturn()
                .getResponse();
    }

    /**
     * Renova como o painel: cookie de renovação da resposta anterior e o XSRF-TOKEN do login (o
     * navegador guarda o cookie CSRF; ele só é gravado quando é criado).
     */
    private MockHttpServletResponse renovarPainel(
            MockHttpServletResponse anterior, MockHttpServletResponse login, boolean comCsrf)
            throws Exception {
        Cookie renovacao = cookie(anterior, "bf_renovacao");
        Cookie csrf = cookie(login, "XSRF-TOKEN");
        var requisicao = post("/v1/auth/renovacao").cookie(renovacao);
        if (csrf != null) {
            requisicao = requisicao.cookie(csrf);
            if (comCsrf) {
                requisicao = requisicao.header("X-XSRF-TOKEN", csrf.getValue());
            }
        }
        return mvc.perform(requisicao).andReturn().getResponse();
    }

    private MockHttpServletResponse me(String tokenAcesso) throws Exception {
        return mvc.perform(get("/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAcesso))
                .andReturn()
                .getResponse();
    }

    private MockHttpServletResponse logout(String tokenAcesso) throws Exception {
        return mvc.perform(
                        post("/v1/auth/logout")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAcesso))
                .andReturn()
                .getResponse();
    }

    private String tokenRenovacao(MockHttpServletResponse resposta) throws Exception {
        return corpo(resposta).get("tokenRenovacao").asString();
    }

    private JsonNode corpo(MockHttpServletResponse resposta) throws Exception {
        return json.readTree(resposta.getContentAsString());
    }

    private static String setCookie(MockHttpServletResponse resposta, String nome) {
        return resposta.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(cabecalho -> cabecalho.startsWith(nome + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("sem Set-Cookie para " + nome));
    }

    private static Cookie cookie(MockHttpServletResponse resposta, String nome) {
        Cookie cookie = resposta.getCookie(nome);
        return cookie == null ? null : new Cookie(nome, cookie.getValue());
    }
}
