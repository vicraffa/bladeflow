package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.cadastro.ApoioDoCadastro;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

/** Troca de senha de quem está logado (SPEC 3.2, P40). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
class TrocaDeSenhaIT {

    private static final String SENHA = ApoioDoCadastro.SENHA;
    private static final String NOVA = "senha-nova-123";
    private static final String ROTA = "/v1/me/senha";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private ApoioDoCadastro apoio;
    private ApoioDeCadastro sessoes;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 62);
        sessoes = new ApoioDeCadastro(mvc, json, jdbc, 63);
    }

    @Test
    void trocaMantemASessaoAtualEEncerraAsOutras() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "ATENDENTE");
        JsonNode atual = entrar(telefone, SENHA);
        JsonNode outra = entrar(telefone, SENHA);

        MockHttpServletResponse troca = trocar(acesso(atual), SENHA, NOVA);

        assertThat(troca.getStatus()).isEqualTo(204);
        assertThat(renovar(atual).getStatus()).isEqualTo(200);
        assertThat(renovar(outra).getStatus()).isEqualTo(401);
        assertThat(sessoes.login(telefone, SENHA).getStatus()).isEqualTo(401);
        assertThat(sessoes.login(telefone, NOVA).getStatus()).isEqualTo(200);
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM auditoria
                                WHERE entidade = 'usuario' AND entidade_id = ?
                                  AND acao = 'SENHA_TROCADA' AND depois = '{"canal":"APP"}'::jsonb
                                """,
                                id))
                .isEqualTo(1);
    }

    @Test
    void senhaAtualErradaNaoMudaNadaNemEncerraSessoes() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "CLIENTE");
        JsonNode atual = entrar(telefone, SENHA);
        JsonNode outra = entrar(telefone, SENHA);

        MockHttpServletResponse troca = trocar(acesso(atual), "errada-123", NOVA);

        assertThat(troca.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(troca)).isEqualTo("SENHA_ATUAL_INCORRETA");
        assertThat(renovar(outra).getStatus()).isEqualTo(200);
        assertThat(sessoes.login(telefone, SENHA).getStatus()).isEqualTo(200);
        assertThat(auditorias(id)).isZero();
    }

    @Test
    void repetirDepoisDaTrocaRecusaSemEfeito() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "BARBEIRO");
        String token = acesso(entrar(telefone, SENHA));

        assertThat(trocar(token, SENHA, NOVA).getStatus()).isEqualTo(204);
        MockHttpServletResponse repeticao = trocar(token, SENHA, NOVA);

        assertThat(repeticao.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(repeticao)).isEqualTo("SENHA_ATUAL_INCORRETA");
        assertThat(auditorias(id)).isEqualTo(1);
        assertThat(sessoes.login(telefone, NOVA).getStatus()).isEqualTo(200);
    }

    @Test
    void duasTrocasAoMesmoTempoSoUmaPassa() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "CLIENTE");
        String token = acesso(entrar(telefone, SENHA));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> primeira = () -> trocar(token, SENHA, NOVA).getStatus();
            Callable<Integer> segunda = () -> trocar(token, SENHA, "outra-senha-456").getStatus();
            Future<Integer> a = executor.submit(primeira);
            Future<Integer> b = executor.submit(segunda);
            assertThat(new int[] {a.get(), b.get()}).containsExactlyInAnyOrder(204, 422);
        } finally {
            executor.shutdownNow();
        }
        assertThat(auditorias(id)).isEqualTo(1);
    }

    @Test
    void cincoErrosBloqueiamATrocaMasNaoOLogin() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, "CLIENTE");
        String token = acesso(entrar(telefone, SENHA));

        for (int i = 0; i < 5; i++) {
            assertThat(trocar(token, "errada-123", NOVA).getStatus()).isEqualTo(422);
        }
        MockHttpServletResponse bloqueada = trocar(token, SENHA, NOVA);

        assertThat(bloqueada.getStatus()).isEqualTo(429);
        assertThat(apoio.codigo(bloqueada)).isEqualTo("LIMITE_TENTATIVAS");
        assertThat(sessoes.login(telefone, SENHA).getStatus()).isEqualTo(200);
    }

    /**
     * Regressão (revisão do PR #34): o limite era conferido antes da trava da conta. Pedidos
     * simultâneos com a senha errada passavam todos pela conferência, entravam na fila da trava e
     * testavam a senha mesmo depois de as 5 falhas esgotarem o limite.
     */
    @Test
    void errosSimultaneosNaoPassamDoLimite() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, "CLIENTE");
        String token = acesso(entrar(telefone, SENHA));
        int pedidos = 7;

        ExecutorService executor = Executors.newFixedThreadPool(pedidos);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Integer>> respostas = new ArrayList<>();
            for (int i = 0; i < pedidos; i++) {
                respostas.add(
                        executor.submit(() -> {
                            largada.await();
                            return trocar(token, "errada-123", NOVA).getStatus();
                        }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<Integer> resposta : respostas) {
                status.add(resposta.get());
            }
            assertThat(status).filteredOn(s -> s == 422).hasSize(5);
            assertThat(status).filteredOn(s -> s == 429).hasSize(pedidos - 5);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void senhaNovaForaDoTamanhoERecusada() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, "CLIENTE");
        String token = acesso(entrar(telefone, SENHA));

        MockHttpServletResponse curta = trocar(token, SENHA, "1234567");
        MockHttpServletResponse longa = trocar(token, SENHA, "x".repeat(129));

        assertThat(curta.getStatus()).isEqualTo(400);
        assertThat(apoio.codigo(curta)).isEqualTo("VALIDACAO");
        assertThat(longa.getStatus()).isEqualTo(400);
        assertThat(sessoes.login(telefone, SENHA).getStatus()).isEqualTo(200);
    }

    @Test
    void semLoginRespondeNaoAutenticado() throws Exception {
        assertThat(trocar(null, SENHA, NOVA).getStatus()).isEqualTo(401);
    }

    @Test
    void contaDesativadaComTokenAindaValidoNaoTroca() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "ATENDENTE");
        String token = acesso(entrar(telefone, SENHA));
        jdbc.update("UPDATE usuario SET ativo = false WHERE id = ?", id);

        MockHttpServletResponse troca = trocar(token, SENHA, NOVA);

        assertThat(troca.getStatus()).isEqualTo(401);
        assertThat(apoio.codigo(troca)).isEqualTo("SESSAO_INVALIDA");
        assertThat(auditorias(id)).isZero();
    }

    @Test
    void minhaContaTrazOTelefone() throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, "ADMIN");

        JsonNode conta = apoio.corpo(apoio.get(acesso(entrar(telefone, SENHA)), "/v1/me"));

        assertThat(conta.get("telefone").asString()).isEqualTo(telefone);
        assertThat(conta.get("nome").asString()).isNotBlank();
    }

    private JsonNode entrar(String telefone, String senha) throws Exception {
        MockHttpServletResponse login = sessoes.login(telefone, senha);
        assertThat(login.getStatus()).isEqualTo(200);
        return sessoes.corpo(login);
    }

    private static String acesso(JsonNode sessao) {
        return sessao.get("tokenAcesso").asString();
    }

    private MockHttpServletResponse renovar(JsonNode sessao) throws Exception {
        return sessoes.enviar(
                "/v1/auth/renovacao",
                Map.of("tokenRenovacao", sessao.get("tokenRenovacao").asString()),
                sessoes.ip());
    }

    private MockHttpServletResponse trocar(String token, String atual, String nova)
            throws Exception {
        return apoio.put(token, ROTA, Map.of("senhaAtual", atual, "novaSenha", nova));
    }

    private int auditorias(long id) {
        return apoio.contar(
                """
                SELECT count(*) FROM auditoria
                WHERE entidade = 'usuario' AND entidade_id = ? AND acao = 'SENHA_TROCADA'
                """,
                id);
    }
}
