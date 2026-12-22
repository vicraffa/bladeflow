package com.bladeflow.assinatura;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.assinatura.aplicacao.ExpirarAssinaturas;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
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

/**
 * Renovação, cancelamento, expiração e leituras (SPEC 4.4, 4.6, P29, P37). Contratada na sexta
 * 04/12/2026: ciclo 1 de 04/12 a 04/01 (exclusivo).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class RenovacaoECancelamentoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired ExpirarAssinaturas job;

    private CenarioDaAssinatura cenario;
    private CenarioDaAssinatura.Cliente cliente;
    private long assinatura;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAssinatura(mvc, json, jdbc, senhas, 26);
        cliente = cenario.cliente();
        assinatura = cenario.id(cenario.contratar(cenario.admin, cliente.id(), null));
    }

    @Test
    void antecipadaComecaNoFimDoAtualComOPrecoAtual() throws Exception {
        cenario.apoio.put(
                cenario.admin,
                "/v1/planos/" + cenario.plano,
                cenario.corpoDoPlano("Mensal reajustado", "109.90", 1));

        MockHttpServletResponse renovada = cenario.renovar(cenario.admin, assinatura, 2);

        assertThat(renovada.getStatus()).isEqualTo(200);
        JsonNode corpo = cenario.apoio.corpo(renovada);
        assertThat(corpo.get("situacao").asString()).isEqualTo("RENOVADA");
        JsonNode futuro = corpo.get("cicloFuturo");
        assertThat(futuro.get("numero").asInt()).isEqualTo(2);
        assertThat(futuro.get("inicio").asString()).isEqualTo("2027-01-04");
        assertThat(futuro.get("fim").asString()).isEqualTo("2027-02-04");
        assertThat(futuro.get("precoPago").asString()).isEqualTo("109.90");
        assertThat(corpo.get("cicloAtual").get("precoPago").asString()).isEqualTo("99.90");
        assertThat(corpo.get("validoAte").asString()).isEqualTo("2027-02-03");
    }

    @Test
    void umCicloFuturoNoMaximoENumeroErradoDivergem() throws Exception {
        MockHttpServletResponse errado = cenario.renovar(cenario.admin, assinatura, 3);
        cenario.id(cenario.renovar(cenario.admin, assinatura, 2));
        MockHttpServletResponse segundoFuturo = cenario.renovar(cenario.admin, assinatura, 3);

        assertThat(errado.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(errado)).isEqualTo("CICLO_DIVERGENTE");
        assertThat(segundoFuturo.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(segundoFuturo)).isEqualTo("CICLO_DIVERGENTE");
    }

    @Test
    void expiradaRecomecaHojeERedefineADataBase() throws Exception {
        relogio.avancar(Duration.ofDays(40));
        cenario.entrarDeNovo();
        job.executar();
        assertThat(cenario.status(assinatura)).isEqualTo("EXPIRADA");

        JsonNode corpo = cenario.apoio.corpo(cenario.renovar(cenario.admin, assinatura, 2));

        assertThat(corpo.get("status").asString()).isEqualTo("ATIVA");
        assertThat(corpo.get("dataBase").asString()).isEqualTo("2027-01-13");
        assertThat(corpo.get("cicloAtual").get("inicio").asString()).isEqualTo("2027-01-13");
        assertThat(corpo.get("cicloAtual").get("fim").asString()).isEqualTo("2027-02-13");
    }

    @Test
    void cancelamentoAgendadoBloqueiaARenovacaoEPodeSerDesfeito() throws Exception {
        String rota = "/v1/assinaturas/" + assinatura + "/cancelamento";

        JsonNode cancelada = cenario.apoio.corpo(cenario.apoio.post(cenario.admin, rota, null));
        cenario.apoio.post(cenario.admin, rota, null);
        MockHttpServletResponse renovar = cenario.renovar(cenario.admin, assinatura, 2);
        assertThat(cenario.apoio.delete(cenario.admin, rota).getStatus()).isEqualTo(204);
        JsonNode desfeita =
                cenario.apoio.corpo(
                        cenario.apoio.get(cenario.admin, "/v1/assinaturas/" + assinatura));

        assertThat(cancelada.get("status").asString()).isEqualTo("ATIVA");
        assertThat(cancelada.get("situacao").asString()).isEqualTo("CANCELAMENTO_AGENDADO");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM auditoria WHERE entidade = 'assinatura'"
                                        + " AND entidade_id = ? AND acao = 'CANCELAMENTO_AGENDADO'",
                                Integer.class,
                                assinatura))
                .isEqualTo(1);
        assertThat(renovar.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(renovar)).isEqualTo("CANCELAMENTO_AGENDADO");
        assertThat(desfeita.get("situacao").asString()).isEqualTo("A_VENCER");
    }

    @Test
    void peloAgendadorTambemExpira() throws Exception {
        CenarioDaAssinatura.Cliente outro = cenario.cliente();
        long id = cenario.id(cenario.contratar(cenario.admin, outro.id(), null));

        relogio.avancar(Duration.ofDays(31));
        job.agendado();

        assertThat(cenario.status(id)).isEqualTo("EXPIRADA");
    }

    @Test
    void jobCancelaOAgendadoExpiraOResto() throws Exception {
        CenarioDaAssinatura.Cliente outro = cenario.cliente();
        long semCancelamento = cenario.id(cenario.contratar(cenario.admin, outro.id(), null));
        cenario.apoio.post(cenario.admin, "/v1/assinaturas/" + assinatura + "/cancelamento", null);
        CenarioDaAssinatura.Cliente renovado = cenario.cliente();
        long comFuturo = cenario.id(cenario.contratar(cenario.admin, renovado.id(), null));
        cenario.id(cenario.renovar(cenario.admin, comFuturo, 2));

        relogio.avancar(Duration.ofDays(31));
        job.executar();

        assertThat(cenario.status(assinatura)).isEqualTo("CANCELADA");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT cancelada_em IS NOT NULL FROM assinatura WHERE id = ?",
                                Boolean.class,
                                assinatura))
                .isTrue();
        assertThat(cenario.status(semCancelamento)).isEqualTo("EXPIRADA");
        assertThat(cenario.status(comFuturo)).isEqualTo("ATIVA");
    }

    @Test
    void clienteVeAPropriaComOStatusPelasDatasMesmoSemOJob() throws Exception {
        String token = cenario.apoio.token(cliente.telefone());
        JsonNode minha = cenario.apoio.corpo(cenario.apoio.get(token, "/v1/me/assinatura"));
        assertThat(minha.get("id").asLong()).isEqualTo(assinatura);

        CenarioDaAssinatura.Cliente outro = cenario.cliente();
        String doOutro = cenario.apoio.token(outro.telefone());
        assertThat(cenario.apoio.get(doOutro, "/v1/me/assinatura").getStatus()).isEqualTo(404);
        assertThat(cenario.apoio.get(token, "/v1/assinaturas/" + assinatura).getStatus())
                .isEqualTo(403);

        relogio.avancar(Duration.ofDays(31));
        token = cenario.apoio.token(cliente.telefone());
        JsonNode vencida = cenario.apoio.corpo(cenario.apoio.get(token, "/v1/me/assinatura"));

        assertThat(cenario.status(assinatura)).isEqualTo("ATIVA");
        assertThat(vencida.get("status").asString()).isEqualTo("EXPIRADA");
        assertThat(vencida.get("cicloAtual").isNull()).isTrue();
    }

    @Test
    void listaDasQueVencemNaSemanaParaARecepcao() throws Exception {
        relogio.avancar(Duration.ofDays(26));
        String atendente = cenario.apoio.entrarComo("ATENDENTE");

        JsonNode vencendo =
                cenario.apoio.corpo(
                        cenario.apoio.get(atendente, "/v1/assinaturas?filtro=VENCENDO"));

        assertThat(vencendo.valueStream().map(a -> a.get("id").asLong())).contains(assinatura);
        assertThat(
                        cenario.apoio
                                .post(
                                        atendente,
                                        "/v1/assinaturas/" + assinatura + "/cancelamento",
                                        Map.of())
                                .getStatus())
                .isEqualTo(403);
    }
}
