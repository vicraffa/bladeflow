package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.HOJE;
import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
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

/**
 * Encaixe pelo painel (SPEC 4.1, P13, P35): sem antecedência mínima; fora da jornada ou em bloqueio
 * só com confirmação; dentro do funcionamento; nunca sobreposto. Relógio: sexta 04/12 10:00. Ana:
 * 09–12 e 13–18; Bruno: 09–19; unidade 09–19 de segunda a sábado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class EncaixeIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private CenarioDaAgenda.SessaoPainel recepcao;
    private CenarioDaAgenda.Cliente cliente;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 20);
        recepcao = cenario.painel("ATENDENTE");
        cliente = cenario.cliente();
    }

    @Test
    void foraDaJornadaPedeConfirmacaoEConfirmadoEntraNaAuditoria() throws Exception {
        MockHttpServletResponse sem = encaixe(SEGUNDA, "12:00", cenario.ana, false);

        assertThat(sem.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(sem)).isEqualTo("CONFIRMACAO_NECESSARIA");
        assertThat(cenario.apoio.corpo(sem).get("avisos").get(0).asString())
                .isEqualTo("FORA_DA_JORNADA");

        MockHttpServletResponse confirmado = encaixe(SEGUNDA, "12:00", cenario.ana, true);

        assertThat(confirmado.getStatus()).isEqualTo(201);
        JsonNode corpo = cenario.apoio.corpo(confirmado);
        assertThat(corpo.get("encaixe").asBoolean()).isTrue();
        assertThat(corpo.get("origem").asString()).isEqualTo("PAINEL");
        String auditoria =
                jdbc.queryForObject(
                        "SELECT depois::text FROM auditoria WHERE entidade = 'agendamento'"
                                + " AND entidade_id = ? AND acao = 'AGENDAMENTO_CRIADO'",
                        String.class,
                        corpo.get("id").asLong());
        assertThat(auditoria).contains("FORA_DA_JORNADA").contains("\"encaixe\": true");
    }

    @Test
    void ignoraAAntecedenciaMinima() throws Exception {
        MockHttpServletResponse normal =
                cenario.agendarPeloPainel(recepcao, HOJE, "10:15", cenario.bruno, cliente.id());
        assertThat(cenario.apoio.codigo(normal)).isEqualTo("ANTECEDENCIA_INSUFICIENTE");

        assertThat(encaixe(HOJE, "10:15", cenario.bruno, false).getStatus()).isEqualTo(201);
    }

    @Test
    void emBloqueioPedeConfirmacao() throws Exception {
        cenario.apoio.post(
                cenario.admin,
                "/v1/barbeiros/" + cenario.bruno + "/bloqueios",
                Map.of(
                        "inicio", SEGUNDA + "T15:00:00-03:00",
                        "fim", SEGUNDA + "T16:00:00-03:00",
                        "motivo", "Compromisso"));

        MockHttpServletResponse sem = encaixe(SEGUNDA, "15:00", cenario.bruno, false);

        assertThat(cenario.apoio.corpo(sem).get("avisos").get(0).asString())
                .isEqualTo("HORARIO_BLOQUEADO");
        assertThat(encaixe(SEGUNDA, "15:00", cenario.bruno, true).getStatus()).isEqualTo(201);
    }

    @Test
    void nuncaSobrepoeNemSaiDoFuncionamento() throws Exception {
        CenarioDaAgenda.Cliente outro = cenario.cliente();
        cenario.id(cenario.agendar(outro.token(), SEGUNDA, "10:00", cenario.bruno));

        MockHttpServletResponse sobreposto = encaixe(SEGUNDA, "10:15", cenario.bruno, true);
        MockHttpServletResponse fechado = encaixe(SEGUNDA, "18:45", cenario.bruno, true);

        assertThat(sobreposto.getStatus()).isEqualTo(409);
        assertThat(cenario.apoio.codigo(sobreposto)).isEqualTo("HORARIO_INDISPONIVEL");
        assertThat(fechado.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(fechado)).isEqualTo("FORA_DO_FUNCIONAMENTO");
    }

    @Test
    void soPeloPainelEComBarbeiro() throws Exception {
        MockHttpServletResponse peloApp =
                cenario.apoio.post(
                        cliente.token(),
                        "/v1/agendamentos",
                        cenario.encaixe(SEGUNDA, "12:00", cenario.ana, cliente.id(), true));
        Map<String, Object> semBarbeiro =
                new java.util.HashMap<>(
                        cenario.encaixe(SEGUNDA, "12:00", cenario.ana, cliente.id(), true));
        semBarbeiro.put("barbeiroId", null);

        assertThat(peloApp.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(peloApp)).isEqualTo("ENCAIXE_SO_NO_PAINEL");
        assertThat(cenario.postPeloPainel(recepcao, "/v1/agendamentos", semBarbeiro).getStatus())
                .isEqualTo(400);
    }

    private MockHttpServletResponse encaixe(
            String data, String hora, long barbeiro, boolean confirmo) throws Exception {
        return cenario.postPeloPainel(
                recepcao,
                "/v1/agendamentos",
                cenario.encaixe(data, hora, barbeiro, cliente.id(), confirmo));
    }
}
