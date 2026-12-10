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

/** Equipe (P27, ADR-0030): criação, perfis, desativação, proteções e o último ADMIN. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class EquipeIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private ApoioDoCadastro apoio;
    private String admin;
    private long adminId;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 48);
        String telefone = apoio.telefone();
        adminId = apoio.usuario(telefone, "ADMIN");
        admin = apoio.token(telefone);
    }

    @Test
    void criaSemSenhaListaEAproveitaContaDeCliente() throws Exception {
        String telefone = apoio.telefone();
        MockHttpServletResponse criado = criar("Nova Atendente", telefone, "ATENDENTE");

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = apoio.corpo(criado);
        long id = corpo.get("id").asLong();
        assertThat(corpo.get("situacao").asString()).isEqualTo("AGUARDANDO_PRIMEIRO_ACESSO");
        assertThat(corpo.get("perfis").toString()).isEqualTo("[\"ATENDENTE\"]");
        assertThat(apoio.corpo(apoio.get(admin, "/v1/usuarios")).findValues("id"))
                .extracting(JsonNode::asLong)
                .contains(id, adminId);
        assertThat(auditorias(id, "EQUIPE_CRIADO")).isEqualTo(1);
        assertThat(apoio.codigo(criar("Outra", telefone, "ADMIN"))).isEqualTo("JA_NA_EQUIPE");

        // Conta de cliente do telefone ganha os perfis e continua cliente.
        String doCliente = apoio.telefone();
        long cliente = apoio.usuario(doCliente, "CLIENTE");
        JsonNode promovido =
                apoio.corpo(criar("Cliente Promovido", doCliente, "ADMIN", "ATENDENTE"));
        assertThat(promovido.get("id").asLong()).isEqualTo(cliente);
        assertThat(promovido.get("situacao").asString()).isEqualTo("ATIVO");
        assertThat(promovido.get("perfis").toString()).isEqualTo("[\"ADMIN\",\"ATENDENTE\"]");
        assertThat(
                        apoio.contar(
                                "SELECT count(*) FROM usuario_perfil WHERE usuario_id = ?",
                                cliente))
                .isEqualTo(3);
    }

    @Test
    void validacoesEAutorizacao() throws Exception {
        assertThat(criar("", apoio.telefone(), "ATENDENTE").getStatus()).isEqualTo(400);
        assertThat(criar("Sem perfil", apoio.telefone()).getStatus()).isEqualTo(400);
        assertThat(criar("Barbeiro", apoio.telefone(), "BARBEIRO").getStatus()).isEqualTo(400);

        String atendente = apoio.entrarComo("ATENDENTE");
        assertThat(apoio.get(atendente, "/v1/usuarios").getStatus()).isEqualTo(403);
        assertThat(
                        apoio.post(atendente, "/v1/usuarios/" + adminId + "/desativacao", null)
                                .getStatus())
                .isEqualTo(403);
        assertThat(apoio.post(admin, "/v1/usuarios/999999999/desativacao", null).getStatus())
                .isEqualTo(404);
        // Cliente não é da equipe: 404.
        long cliente = apoio.usuario(apoio.telefone(), "CLIENTE");
        assertThat(apoio.post(admin, "/v1/usuarios/" + cliente + "/desativacao", null).getStatus())
                .isEqualTo(404);
    }

    @Test
    void mudarPerfisEncerraAsSessoesEIgualNaoFazNada() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "ATENDENTE");
        String renovacao = tokenRenovacao(telefone);

        JsonNode depois = apoio.corpo(perfis(id, "ADMIN", "ATENDENTE"));
        assertThat(depois.get("perfis").toString()).isEqualTo("[\"ADMIN\",\"ATENDENTE\"]");
        assertThat(renovar(renovacao).getStatus()).isEqualTo(401);

        String nova = tokenRenovacao(telefone);
        assertThat(perfis(id, "ATENDENTE", "ADMIN").getStatus()).isEqualTo(200);
        assertThat(auditorias(id, "PERFIS_ALTERADOS")).isEqualTo(1);
        assertThat(renovar(nova).getStatus()).isEqualTo(200);

        assertThat(apoio.codigo(perfis(id))).isEqualTo("SEM_PERFIL_DA_EQUIPE");
        // Barbeiro pode ficar só com o perfil de barbeiro.
        long barbeiro = apoio.usuario(apoio.telefone(), "BARBEIRO", "ATENDENTE");
        assertThat(apoio.corpo(perfis(barbeiro)).get("perfis").toString())
                .isEqualTo("[\"BARBEIRO\"]");
    }

    @Test
    void adminNaoTiraOProprioAcesso() throws Exception {
        assertThat(apoio.codigo(perfis(adminId, "ATENDENTE"))).isEqualTo("PROPRIO_ACESSO");
        MockHttpServletResponse proprio =
                apoio.post(admin, "/v1/usuarios/" + adminId + "/desativacao", null);
        assertThat(proprio.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(proprio)).isEqualTo("PROPRIO_ACESSO");
    }

    @Test
    void desativarEReativarSaoIdempotentes() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.usuario(telefone, "ATENDENTE");
        String renovacao = tokenRenovacao(telefone);
        String rota = "/v1/usuarios/" + id;

        JsonNode primeira = apoio.corpo(apoio.post(admin, rota + "/desativacao", null));
        JsonNode segunda = apoio.corpo(apoio.post(admin, rota + "/desativacao", null));

        assertThat(primeira.get("situacao").asString()).isEqualTo("DESATIVADO");
        assertThat(segunda.get("situacao").asString()).isEqualTo("DESATIVADO");
        assertThat(auditorias(id, "EQUIPE_DESATIVADO")).isEqualTo(1);
        assertThat(renovar(renovacao).getStatus()).isEqualTo(401);
        assertThat(login(telefone).getStatus()).isEqualTo(401);

        apoio.post(admin, rota + "/reativacao", null);
        JsonNode reativada = apoio.corpo(apoio.post(admin, rota + "/reativacao", null));
        assertThat(reativada.get("situacao").asString()).isEqualTo("ATIVO");
        assertThat(auditorias(id, "EQUIPE_REATIVADO")).isEqualTo(1);
        assertThat(login(telefone).getStatus()).isEqualTo(200);
    }

    @Test
    void doisAdminsSeDesativandoAoMesmoTempoSobraUm() throws Exception {
        String telefoneB = apoio.telefone();
        long b = apoio.usuario(telefoneB, "ADMIN");
        String adminB = apoio.token(telefoneB);
        // Só os dois ADMIN deste teste ficam ativos.
        jdbc.update(
                """
                UPDATE usuario SET ativo = false
                 WHERE id IN (SELECT usuario_id FROM usuario_perfil WHERE perfil = 'ADMIN')
                   AND id NOT IN (?, ?)
                """,
                adminId,
                b);

        List<Integer> status =
                emParalelo(
                        () -> apoio.post(admin, "/v1/usuarios/" + b + "/desativacao", null),
                        () -> apoio.post(adminB, "/v1/usuarios/" + adminId + "/desativacao", null));

        assertThat(status).containsExactlyInAnyOrder(200, 409);
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM usuario u JOIN usuario_perfil p
                                    ON p.usuario_id = u.id AND p.perfil = 'ADMIN'
                                 WHERE u.ativo
                                """))
                .isEqualTo(1);

        // O que sobrou não perde o ADMIN para o desativado (token ainda válido).
        long restante = status.get(0) == 200 ? adminId : b;
        String desativado = restante == adminId ? adminB : admin;
        assertThat(
                        apoio.codigo(
                                apoio.put(
                                        desativado,
                                        "/v1/usuarios/" + restante + "/perfis",
                                        Map.of("perfis", List.of("ATENDENTE")))))
                .isEqualTo("ULTIMO_ADMIN");
    }

    @SafeVarargs
    private List<Integer> emParalelo(Callable<MockHttpServletResponse>... tarefas)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tarefas.length);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<MockHttpServletResponse>> futuros = new ArrayList<>();
            for (Callable<MockHttpServletResponse> tarefa : tarefas) {
                futuros.add(
                        executor.submit(() -> {
                            largada.await();
                            return tarefa.call();
                        }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<MockHttpServletResponse> futuro : futuros) {
                status.add(futuro.get().getStatus());
            }
            return status;
        } finally {
            executor.shutdownNow();
        }
    }

    private MockHttpServletResponse criar(String nome, String telefone, String... perfis)
            throws Exception {
        return apoio.post(
                admin,
                "/v1/usuarios",
                Map.of("nome", nome, "telefone", telefone, "perfis", List.of(perfis)));
    }

    private MockHttpServletResponse perfis(long id, String... perfis) throws Exception {
        return apoio.put(
                admin, "/v1/usuarios/" + id + "/perfis", Map.of("perfis", List.of(perfis)));
    }

    private MockHttpServletResponse login(String telefone) throws Exception {
        return apoio.post(
                null,
                "/v1/auth/login",
                Map.of("telefone", telefone, "senha", ApoioDoCadastro.SENHA, "canal", "APP"));
    }

    private String tokenRenovacao(String telefone) throws Exception {
        return apoio.corpo(login(telefone)).get("tokenRenovacao").asString();
    }

    private MockHttpServletResponse renovar(String token) throws Exception {
        return apoio.post(null, "/v1/auth/renovacao", Map.of("tokenRenovacao", token));
    }

    private int auditorias(long id, String acao) {
        return apoio.contar(
                "SELECT count(*) FROM auditoria WHERE entidade = 'usuario' AND entidade_id = ? AND acao = ?",
                id,
                acao);
    }
}
