package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.agenda.aplicacao.MarcarNaoAtualizados;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pendência "não atualizado" e contagem das abas para o painel (P01, P36, P39). Na segunda 07/12:
 * Corte com a Ana às 10:00 e às 11:00 e com o Bruno às 14:00; o relógio vai para as 15:00 e o job
 * marca os dois primeiros.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class PendenciasIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired MarcarNaoAtualizados job;

    private CenarioDaAgenda cenario;
    private String atendente;
    private long dezHoras;
    private long onzeHoras;
    private long doBruno;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 33);
        dezHoras = agendar("10:00", cenario.ana);
        onzeHoras = agendar("11:00", cenario.ana);
        doBruno = agendar("14:00", cenario.bruno);
        relogio.avancar(Duration.ofDays(3).plusHours(5));
        job.executar();
        atendente = cenario.equipe("ATENDENTE");
        cenario.admin = cenario.equipe("ADMIN");
    }

    @Test
    void listaOsNaoAtualizadosPaginadaPorInicio() throws Exception {
        JsonNode primeira =
                get("/v1/pendencias/nao-atualizado?tamanho=1&unidadeId=" + cenario.unidade);
        JsonNode segunda =
                get(
                        "/v1/pendencias/nao-atualizado?tamanho=1&pagina=1&unidadeId="
                                + cenario.unidade);

        assertThat(ids(primeira)).containsExactly(dezHoras);
        assertThat(ids(segunda)).containsExactly(onzeHoras);
        assertThat(primeira.get("total").asLong()).isEqualTo(2);
        assertThat(primeira.get("itens").get(0).get("status").asString())
                .isEqualTo("NAO_ATUALIZADO");

        cenario.patch(
                atendente,
                "/v1/agendamentos/" + dezHoras + "/status",
                Map.of("status", "CONCLUIDO"));
        assertThat(ids(get("/v1/pendencias/nao-atualizado?unidadeId=" + cenario.unidade)))
                .containsExactly(onzeHoras);
    }

    @Test
    void contagemDasTresAbasESoma() throws Exception {
        cenario.patch(
                atendente,
                "/v1/agendamentos/" + dezHoras + "/status",
                Map.of("status", "CONCLUIDO"));
        jdbc.update("UPDATE agendamento SET barbeiro_id = NULL WHERE id = ?", doBruno);

        JsonNode contagem = get("/v1/pendencias/contagem?unidadeId=" + cenario.unidade);

        assertThat(contagem.get("semPagamento").asLong()).isEqualTo(1);
        assertThat(contagem.get("naoAtualizado").asLong()).isEqualTo(1);
        assertThat(contagem.get("semBarbeiro").asLong()).isEqualTo(1);
        assertThat(contagem.get("total").asLong()).isEqualTo(3);
    }

    @Test
    void filtroDeUnidadeEPerfis() throws Exception {
        long outra = cenario.apoio.unidade(cenario.admin, "Outra " + UUID.randomUUID());
        String barbeiro = cenario.barbeiroLogado("Caio").token();

        assertThat(get("/v1/pendencias/nao-atualizado?unidadeId=" + outra).get("total").asLong())
                .isZero();
        assertThat(get("/v1/pendencias/contagem?unidadeId=" + outra).get("total").asLong())
                .isZero();
        assertThat(cenario.apoio.get(barbeiro, "/v1/pendencias/nao-atualizado").getStatus())
                .isEqualTo(403);
        assertThat(cenario.apoio.get(barbeiro, "/v1/pendencias/contagem").getStatus())
                .isEqualTo(403);
        assertThat(
                        cenario.apoio
                                .get(atendente, "/v1/pendencias/nao-atualizado?tamanho=101")
                                .getStatus())
                .isEqualTo(400);
    }

    private long agendar(String hora, long barbeiro) throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        return cenario.id(cenario.agendar(cliente.token(), SEGUNDA, hora, barbeiro));
    }

    private JsonNode get(String rota) throws Exception {
        return cenario.apoio.corpo(cenario.apoio.get(atendente, rota));
    }

    private static List<Long> ids(JsonNode pagina) {
        return pagina.get("itens").valueStream().map(a -> a.get("id").asLong()).toList();
    }
}
