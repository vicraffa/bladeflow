package com.bladeflow.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.List;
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
import tools.jackson.databind.json.JsonMapper;

/** Escrita do cadastro só para o ADMIN; leitura das listas para qualquer autenticado (P27). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class AutorizacaoDoCadastroIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private ApoioDoCadastro apoio;
    private long unidade;
    private long servico;
    private long barbeiro;

    private record Chamada(String metodo, String rota, Object corpo) {}

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, 15);
        String admin = apoio.entrarComo("ADMIN");
        unidade = apoio.unidade(admin, "Autorização");
        servico = apoio.servico(admin, "Corte", 30, "40.00");
        barbeiro = apoio.barbeiro(admin, unidade);
    }

    @Test
    void escritaEDetalheDoBarbeiroSoParaOAdmin() throws Exception {
        for (String perfil : List.of("ATENDENTE", "BARBEIRO", "CLIENTE")) {
            String token = apoio.entrarComo(perfil);
            for (Chamada chamada : restritas()) {
                MockHttpServletResponse resposta = chamar(token, chamada);
                assertThat(resposta.getStatus())
                        .as(perfil + " " + chamada.metodo() + " " + chamada.rota())
                        .isEqualTo(403);
                assertThat(apoio.codigo(resposta)).isEqualTo("SEM_PERMISSAO");
            }
        }
    }

    @Test
    void listasParaQualquerAutenticadoENadaSemToken() throws Exception {
        String cliente = apoio.entrarComo("CLIENTE");
        for (String rota :
                List.of(
                        "/v1/unidades",
                        "/v1/unidades/" + unidade,
                        "/v1/unidades/" + unidade + "/excecoes",
                        "/v1/servicos",
                        "/v1/barbeiros?unidadeId=" + unidade)) {
            assertThat(apoio.get(cliente, rota).getStatus()).as(rota).isEqualTo(200);
            assertThat(apoio.get(null, rota).getStatus()).as(rota).isEqualTo(401);
        }
        assertThat(apoio.post(null, "/v1/servicos", Map.of("nome", "X")).getStatus())
                .isEqualTo(401);
    }

    private List<Chamada> restritas() {
        Map<String, Object> dadosUnidade =
                Map.of(
                        "nome", "X",
                        "endereco", "Rua X, 1",
                        "telefone", "(11) 3333-4444",
                        "antecedenciaCancelamentoHoras", 2);
        Map<String, Object> dadosServico =
                Map.of("nome", "X", "duracaoMinutos", 30, "precoReferencia", "10.00");
        List<Map<String, Object>> semana =
                List.of(Map.of("diaSemana", 1, "inicio", "09:00", "fim", "12:00"));
        return List.of(
                new Chamada("POST", "/v1/unidades", dadosUnidade),
                new Chamada("PUT", "/v1/unidades/" + unidade, dadosUnidade),
                new Chamada("POST", "/v1/unidades/" + unidade + "/inativacao", null),
                new Chamada("POST", "/v1/unidades/" + unidade + "/reativacao", null),
                new Chamada("PUT", "/v1/unidades/" + unidade + "/funcionamento", semana),
                new Chamada(
                        "PUT",
                        "/v1/unidades/" + unidade + "/excecoes/2026-12-25",
                        Map.of("motivo", "Natal")),
                new Chamada("DELETE", "/v1/unidades/" + unidade + "/excecoes/2026-12-25", null),
                new Chamada("POST", "/v1/servicos", dadosServico),
                new Chamada("PUT", "/v1/servicos/" + servico, dadosServico),
                new Chamada("POST", "/v1/servicos/" + servico + "/inativacao", null),
                new Chamada(
                        "POST",
                        "/v1/barbeiros",
                        Map.of("nome", "X", "telefone", apoio.telefone(), "unidadeId", unidade)),
                new Chamada("GET", "/v1/barbeiros/" + barbeiro, null),
                new Chamada(
                        "PUT",
                        "/v1/barbeiros/" + barbeiro + "/servicos",
                        List.of(Map.of("servicoId", servico, "preco", "10.00"))),
                new Chamada("PUT", "/v1/barbeiros/" + barbeiro + "/jornada", semana),
                new Chamada(
                        "POST",
                        "/v1/barbeiros/" + barbeiro + "/realocacao",
                        Map.of("unidadeId", unidade)),
                new Chamada("POST", "/v1/barbeiros/" + barbeiro + "/inativacao", null),
                new Chamada("GET", "/v1/barbeiros/" + barbeiro + "/bloqueios", null),
                new Chamada(
                        "POST",
                        "/v1/barbeiros/" + barbeiro + "/bloqueios",
                        Map.of(
                                "inicio", "2026-12-05T10:00:00-03:00",
                                "fim", "2026-12-05T11:00:00-03:00",
                                "motivo", "X")),
                new Chamada("DELETE", "/v1/bloqueios/1", null));
    }

    private MockHttpServletResponse chamar(String token, Chamada chamada) throws Exception {
        return switch (chamada.metodo()) {
            case "GET" -> apoio.get(token, chamada.rota());
            case "POST" -> apoio.post(token, chamada.rota(), chamada.corpo());
            case "PUT" -> apoio.put(token, chamada.rota(), chamada.corpo());
            case "DELETE" -> apoio.delete(token, chamada.rota());
            default -> throw new IllegalArgumentException(chamada.metodo());
        };
    }
}
