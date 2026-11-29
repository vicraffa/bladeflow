package com.bladeflow.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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

/** Barbeiros: conta, serviços e preços, jornada, alocação, inativação e bloqueios (P14, P33). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class BarbeirosIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired CanalDeTeste canal;

    private ApoioDoCadastro apoio;
    private String admin;
    private long unidade;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        canal.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 14);
        admin = apoio.entrarComo("ADMIN");
        unidade = apoio.unidade(admin, "Unidade dos barbeiros");
    }

    // ------------------------------------------------------------ conta do barbeiro

    @Test
    void telefoneNovoCriaContaSemSenhaComPrimeiroAcessoPelaRecuperacao() throws Exception {
        String telefone = apoio.telefone();

        MockHttpServletResponse criado = criar("Rui", telefone, unidade);

        assertThat(criado.getStatus()).isEqualTo(201);
        assertThat(apoio.corpo(criado).get("contaExistente").asBoolean()).isFalse();
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM usuario u
                                JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = 'BARBEIRO'
                                WHERE u.telefone = ? AND u.senha_hash IS NULL AND NOT u.telefone_verificado
                                """,
                                telefone))
                .isEqualTo(1);

        apoio.post(null, "/v1/auth/recuperacao", Map.of("telefone", telefone));
        MockHttpServletResponse senhaDefinida =
                apoio.post(
                        null,
                        "/v1/auth/recuperacao/confirmacao",
                        Map.of(
                                "telefone",
                                telefone,
                                "codigo",
                                canal.codigo(telefone),
                                "novaSenha",
                                "senha-do-barbeiro",
                                "canal",
                                "PAINEL"));
        assertThat(senhaDefinida.getStatus()).isEqualTo(204);
    }

    @Test
    void telefoneDoAdminReaproveitaAContaQueGanhaOPerfil() throws Exception {
        String telefone = apoio.telefone();
        long dono = apoio.usuario(telefone, "ADMIN", "ATENDENTE");

        MockHttpServletResponse criado = criar("Outro nome", telefone, unidade);

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = apoio.corpo(criado);
        assertThat(corpo.get("contaExistente").asBoolean()).isTrue();
        assertThat(corpo.get("usuarioId").asLong()).isEqualTo(dono);
        assertThat(
                        jdbc.queryForList(
                                "SELECT perfil FROM usuario_perfil WHERE usuario_id = ?",
                                String.class,
                                dono))
                .containsExactlyInAnyOrder("ADMIN", "ATENDENTE", "BARBEIRO");
        assertThat(apoio.contar("SELECT count(*) FROM usuario WHERE nome = 'Outro nome'")).isZero();
    }

    @Test
    void contaDesativadaOuJaBarbeiroSaoRecusadas() throws Exception {
        String desativado = apoio.telefone();
        long id = apoio.usuario(desativado, "CLIENTE");
        jdbc.update("UPDATE usuario SET ativo = false WHERE id = ?", id);
        String jaBarbeiro = apoio.telefone();
        criar("Rui", jaBarbeiro, unidade);

        MockHttpServletResponse conta = criar("X", desativado, unidade);
        MockHttpServletResponse repetido = criar("Rui", jaBarbeiro, unidade);

        assertThat(conta.getStatus()).isEqualTo(409);
        assertThat(apoio.codigo(conta)).isEqualTo("CONTA_DESATIVADA");
        assertThat(repetido.getStatus()).isEqualTo(409);
        assertThat(apoio.codigo(repetido)).isEqualTo("JA_E_BARBEIRO");
    }

    /**
     * Regressão (revisão do PR #7): dois ADMINs criando barbeiro com o mesmo telefone novo ao mesmo
     * tempo, em unidades diferentes (a trava da unidade não os serializa). Um cria; os outros
     * recebem 409, nunca 500, e só existe uma conta.
     */
    @Test
    void criacaoSimultaneaComOMesmoTelefoneNovoCriaUmaContaSoESemErro500() throws Exception {
        for (int rodada = 0; rodada < 5; rodada++) {
            String telefone = apoio.telefone();
            int simultaneas = 4;
            List<Long> unidades = new ArrayList<>();
            for (int i = 0; i < simultaneas; i++) {
                unidades.add(apoio.unidade(admin, "Corrida " + rodada + "-" + i));
            }
            CountDownLatch largada = new CountDownLatch(1);
            List<Future<MockHttpServletResponse>> respostas = new ArrayList<>();
            try (ExecutorService executor = Executors.newFixedThreadPool(simultaneas)) {
                for (long unidadeDaVez : unidades) {
                    respostas.add(
                            executor.submit(() -> {
                                largada.await();
                                return criar("Rui", telefone, unidadeDaVez);
                            }));
                }
                largada.countDown();
                List<Integer> status = new ArrayList<>();
                for (Future<MockHttpServletResponse> resposta : respostas) {
                    status.add(resposta.get(30, TimeUnit.SECONDS).getStatus());
                }
                assertThat(status).as("rodada " + rodada).containsOnly(201, 409);
                assertThat(status).filteredOn(s -> s == 201).hasSize(1);
            }
            assertThat(apoio.contar("SELECT count(*) FROM usuario WHERE telefone = ?", telefone))
                    .isEqualTo(1);
        }
    }

    @Test
    void auditoriaDaCriacaoNaoLevaNomeNemTelefone() throws Exception {
        String telefone = apoio.telefone();
        long id = apoio.corpo(criar("Nome Bem Unico", telefone, unidade)).get("id").asLong();

        String depois =
                jdbc.queryForObject(
                        "SELECT depois::text FROM auditoria WHERE entidade = 'barbeiro'"
                                + " AND entidade_id = ? AND acao = 'BARBEIRO_CRIADO'",
                        String.class,
                        id);
        assertThat(depois).doesNotContain("Nome Bem Unico").doesNotContain(telefone.substring(3));
    }

    // ------------------------------------------------------------ serviços, jornada, realocação

    @Test
    void servicosEPrecosSaoSubstituidosEAparecemParaOApp() throws Exception {
        long corte = apoio.servico(admin, "Corte", 30, "40.00");
        long barba = apoio.servico(admin, "Barba", 15, "25.00");
        long barbeiro = apoio.barbeiro(admin, unidade);
        String cliente = apoio.entrarComo("CLIENTE");

        MockHttpServletResponse definidos =
                apoio.put(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/servicos",
                        List.of(
                                Map.of("servicoId", corte, "preco", "45"),
                                Map.of("servicoId", barba, "preco", "30.00")));
        assertThat(definidos.getStatus()).isEqualTo(200);
        assertThat(servicosNoApp(cliente, barbeiro))
                .containsEntry(corte, "45.00")
                .containsEntry(barba, "30.00");

        apoio.post(admin, "/v1/servicos/" + barba + "/inativacao", null);
        assertThat(servicosNoApp(cliente, barbeiro)).containsOnlyKeys(corte);

        MockHttpServletResponse inativo =
                apoio.put(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/servicos",
                        List.of(Map.of("servicoId", barba, "preco", "30.00")));
        assertThat(inativo.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(inativo)).isEqualTo("SERVICO_INATIVO");

        MockHttpServletResponse repetido =
                apoio.put(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/servicos",
                        List.of(
                                Map.of("servicoId", corte, "preco", "45"),
                                Map.of("servicoId", corte, "preco", "50")));
        assertThat(repetido.getStatus()).isEqualTo(400);
    }

    @Test
    void jornadaComAlmocoERecusaDeSobreposicao() throws Exception {
        long barbeiro = apoio.barbeiro(admin, unidade);
        String rota = "/v1/barbeiros/" + barbeiro + "/jornada";

        MockHttpServletResponse definida =
                apoio.put(
                        admin,
                        rota,
                        List.of(
                                Map.of("diaSemana", 2, "inicio", "09:00", "fim", "12:00"),
                                Map.of("diaSemana", 2, "inicio", "13:00", "fim", "18:00")));
        assertThat(definida.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(apoio.get(admin, "/v1/barbeiros/" + barbeiro)).get("jornada").size())
                .isEqualTo(2);

        MockHttpServletResponse sobreposta =
                apoio.put(
                        admin,
                        rota,
                        List.of(
                                Map.of("diaSemana", 2, "inicio", "09:00", "fim", "12:00"),
                                Map.of("diaSemana", 2, "inicio", "09:00", "fim", "10:00")));
        assertThat(sobreposta.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(sobreposta)).isEqualTo("HORARIOS_SOBREPOSTOS");
    }

    @Test
    void realocacaoValeNaHoraEFicaNaAuditoria() throws Exception {
        long barbeiro = apoio.barbeiro(admin, unidade);
        long destino = apoio.unidade(admin, "Destino");
        long inativa = apoio.unidade(admin, "Inativa");
        apoio.post(admin, "/v1/unidades/" + inativa + "/inativacao", null);

        MockHttpServletResponse realocado =
                apoio.post(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/realocacao",
                        Map.of("unidadeId", destino));
        apoio.post(
                admin, "/v1/barbeiros/" + barbeiro + "/realocacao", Map.of("unidadeId", destino));
        MockHttpServletResponse paraInativa =
                apoio.post(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/realocacao",
                        Map.of("unidadeId", inativa));

        assertThat(realocado.getStatus()).isEqualTo(200);
        assertThat(apoio.corpo(realocado).get("unidadeId").asLong()).isEqualTo(destino);
        assertThat(
                        apoio.contar(
                                """
                                SELECT count(*) FROM auditoria
                                WHERE entidade = 'barbeiro' AND entidade_id = ? AND acao = 'BARBEIRO_REALOCADO'
                                  AND (antes->>'unidadeId')::bigint = ? AND (depois->>'unidadeId')::bigint = ?
                                """,
                                barbeiro,
                                unidade,
                                destino))
                .isEqualTo(1);
        assertThat(paraInativa.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(paraInativa)).isEqualTo("UNIDADE_INATIVA");
    }

    @Test
    void barbeiroInativoSomeDoAppENaoPodeSerAlterado() throws Exception {
        long barbeiro = apoio.barbeiro(admin, unidade);
        String cliente = apoio.entrarComo("CLIENTE");

        apoio.post(admin, "/v1/barbeiros/" + barbeiro + "/inativacao", null);

        assertThat(idsNoApp(cliente)).doesNotContain(barbeiro);
        MockHttpServletResponse jornada =
                apoio.put(
                        admin,
                        "/v1/barbeiros/" + barbeiro + "/jornada",
                        List.of(Map.of("diaSemana", 1, "inicio", "09:00", "fim", "12:00")));
        assertThat(jornada.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(jornada)).isEqualTo("BARBEIRO_INATIVO");

        apoio.post(admin, "/v1/barbeiros/" + barbeiro + "/reativacao", null);
        assertThat(idsNoApp(cliente)).contains(barbeiro);
    }

    // ------------------------------------------------------------ bloqueios

    @Test
    void bloqueioCriarListarEApagar() throws Exception {
        long barbeiro = apoio.barbeiro(admin, unidade);

        MockHttpServletResponse criado =
                bloquear(barbeiro, "2026-12-05T10:00:00-03:00", "2026-12-05T12:00:00-03:00");

        assertThat(criado.getStatus()).isEqualTo(201);
        JsonNode corpo = apoio.corpo(criado);
        assertThat(corpo.get("inicio").asString()).isEqualTo("2026-12-05T10:00:00-03:00");
        long id = corpo.get("id").asLong();
        assertThat(
                        apoio.corpo(
                                        apoio.get(
                                                admin,
                                                "/v1/barbeiros/"
                                                        + barbeiro
                                                        + "/bloqueios?de=2026-12-05&ate=2026-12-05"))
                                .size())
                .isEqualTo(1);
        String depois =
                jdbc.queryForObject(
                        "SELECT depois::text FROM auditoria WHERE entidade = 'barbeiro'"
                                + " AND entidade_id = ? AND acao = 'BLOQUEIO_CRIADO'",
                        String.class,
                        barbeiro);
        assertThat(depois).doesNotContain("Consulta");

        assertThat(apoio.delete(admin, "/v1/bloqueios/" + id).getStatus()).isEqualTo(204);
        assertThat(apoio.contar("SELECT count(*) FROM bloqueio WHERE id = ?", id)).isZero();
    }

    @Test
    void bloqueioForaDaGradeOuJaTerminadoERecusado() throws Exception {
        long barbeiro = apoio.barbeiro(admin, unidade);
        long adminId =
                jdbc.queryForObject(
                        "SELECT usuario_id FROM auditoria WHERE entidade = 'barbeiro'"
                                + " AND entidade_id = ?",
                        Long.class,
                        barbeiro);
        Long passado =
                jdbc.queryForObject(
                        """
                        INSERT INTO bloqueio (barbeiro_id, inicio, fim, motivo, criado_por, criado_em)
                        VALUES (?, ?, ?, 'Antigo', ?, ?) RETURNING id
                        """,
                        Long.class,
                        barbeiro,
                        Timestamp.from(RelogioDeTeste.INICIO.minus(Duration.ofHours(3))),
                        Timestamp.from(RelogioDeTeste.INICIO.minus(Duration.ofHours(1))),
                        adminId,
                        Timestamp.from(RelogioDeTeste.INICIO.minus(Duration.ofHours(4))));

        MockHttpServletResponse foraDaGrade =
                bloquear(barbeiro, "2026-12-05T10:10:00-03:00", "2026-12-05T12:00:00-03:00");
        MockHttpServletResponse terminado =
                bloquear(barbeiro, "2026-12-03T10:00:00-03:00", "2026-12-03T12:00:00-03:00");
        MockHttpServletResponse apagarPassado = apoio.delete(admin, "/v1/bloqueios/" + passado);

        assertThat(foraDaGrade.getStatus()).isEqualTo(400);
        assertThat(terminado.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(terminado)).isEqualTo("BLOQUEIO_ENCERRADO");
        assertThat(apagarPassado.getStatus()).isEqualTo(422);
        assertThat(apoio.codigo(apagarPassado)).isEqualTo("BLOQUEIO_ENCERRADO");
    }

    // ------------------------------------------------------------ apoio

    private MockHttpServletResponse criar(String nome, String telefone, long unidadeId)
            throws Exception {
        return apoio.post(
                admin,
                "/v1/barbeiros",
                Map.of("nome", nome, "telefone", telefone, "unidadeId", unidadeId));
    }

    private MockHttpServletResponse bloquear(long barbeiro, String inicio, String fim)
            throws Exception {
        return apoio.post(
                admin,
                "/v1/barbeiros/" + barbeiro + "/bloqueios",
                Map.of("inicio", inicio, "fim", fim, "motivo", "Consulta"));
    }

    private Map<Long, String> servicosNoApp(String token, long barbeiro) throws Exception {
        Map<Long, String> precos = new HashMap<>();
        apoio.corpo(apoio.get(token, "/v1/barbeiros?unidadeId=" + unidade))
                .valueStream()
                .filter(b -> b.get("id").asLong() == barbeiro)
                .flatMap(b -> b.get("servicos").valueStream())
                .forEach(s -> precos.put(s.get("servicoId").asLong(), s.get("preco").asString()));
        return precos;
    }

    private List<Long> idsNoApp(String token) throws Exception {
        return apoio.corpo(apoio.get(token, "/v1/barbeiros?unidadeId=" + unidade))
                .valueStream()
                .map(b -> b.get("id").asLong())
                .toList();
    }
}
