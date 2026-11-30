package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.HOJE;
import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.time.Duration;
import java.util.ArrayList;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Prévia e redistribuição nas mudanças de barbeiro com agenda futura (SPEC 4.1, P12, P14, P36;
 * ADR-0023). Relógio: sexta 04/12 10:00. Ana: Corte R$ 40 e Barba, 09–12 e 13–18; Bruno: só Corte
 * R$ 50, 09–19.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class RedistribuicaoIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;
    @Autowired ApplicationEvents eventos;

    private CenarioDaAgenda cenario;
    private String admin;
    private long outraUnidade;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 21);
        admin = cenario.admin;
        outraUnidade = cenario.apoio.unidade(admin, "Outra unidade");
    }

    @Test
    void realocacaoComPreviaVaiParaOLivreMantendoOPreco() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        long agendamento = corteDaAna(cliente, "10:00");

        JsonNode previa =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                admin,
                                "/v1/barbeiros/"
                                        + cenario.ana
                                        + "/realocacao/previa?unidadeId="
                                        + outraUnidade));
        assertThat(previa.size()).isEqualTo(1);
        assertThat(previa.get(0).get("agendamentoId").asLong()).isEqualTo(agendamento);
        assertThat(previa.get(0).get("servicos").get(0).asString()).isEqualTo("Corte");

        MockHttpServletResponse semPrevia = realocarAna(null);
        assertThat(semPrevia.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.codigo(semPrevia)).isEqualTo("CONFIRMACAO_NECESSARIA");
        assertThat(cenario.apoio.corpo(semPrevia).get("afetados").get(0).asLong())
                .isEqualTo(agendamento);
        assertThat(unidadeDaAna()).isEqualTo(cenario.unidade);

        assertThat(realocarAna(List.of(agendamento)).getStatus()).isEqualTo(200);

        assertThat(unidadeDaAna()).isEqualTo(outraUnidade);
        assertThat(barbeiroDe(agendamento)).isEqualTo(cenario.bruno);
        assertThat(
                        jdbc.queryForMap(
                                "SELECT a.sem_preferencia, a.unidade_id, i.preco_snapshot::text AS preco"
                                        + " FROM agendamento a JOIN agendamento_item i"
                                        + " ON i.agendamento_id = a.id WHERE a.id = ?",
                                agendamento))
                .containsEntry("sem_preferencia", true)
                .containsEntry("unidade_id", cenario.unidade)
                .containsEntry("preco", "40.00");
        assertThat(cenario.auditorias(agendamento, "AGENDAMENTO_REDISTRIBUIDO")).isEqualTo(1);
        assertThat(eventos.stream(BarbeiroDoAgendamentoAlterado.class))
                .containsExactly(new BarbeiroDoAgendamentoAlterado(agendamento, cliente.id()));
    }

    @Test
    void semNinguemLivreFicaSemBarbeiro() throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        long agendamento =
                cenario.id(
                        cenario.agendar(
                                cliente.token(),
                                SEGUNDA,
                                "10:00",
                                List.of(cenario.corte, cenario.barba),
                                cenario.ana,
                                null,
                                null));

        assertThat(inativar(cenario.ana, List.of(agendamento)).getStatus()).isEqualTo(200);

        assertThat(barbeiroDe(agendamento)).isNull();
        assertThat(cenario.status(agendamento)).isEqualTo("AGENDADO");
        assertThat(cenario.auditorias(agendamento, "AGENDAMENTO_SEM_BARBEIRO")).isEqualTo(1);
        assertThat(eventos.stream(BarbeiroDoAgendamentoAlterado.class)).isEmpty();
    }

    @Test
    void bloqueioMexeSoNosDoPeriodo() throws Exception {
        long manha = corteDaAna(cenario.cliente(), "10:00");
        long tarde = corteDaAna(cenario.cliente(), "14:00");
        String periodo = "inicio=" + SEGUNDA + "T13:00:00-03:00&fim=" + SEGUNDA + "T15:00:00-03:00";

        JsonNode previa =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                admin,
                                "/v1/barbeiros/" + cenario.ana + "/bloqueios/previa?" + periodo));
        assertThat(previa.size()).isEqualTo(1);
        assertThat(previa.get(0).get("agendamentoId").asLong()).isEqualTo(tarde);

        MockHttpServletResponse bloqueio =
                cenario.apoio.post(
                        admin,
                        "/v1/barbeiros/" + cenario.ana + "/bloqueios?idsPrevia=" + tarde,
                        Map.of(
                                "inicio", SEGUNDA + "T13:00:00-03:00",
                                "fim", SEGUNDA + "T15:00:00-03:00",
                                "motivo", "Curso"));

        assertThat(bloqueio.getStatus()).isEqualTo(201);
        assertThat(barbeiroDe(manha)).isEqualTo(cenario.ana);
        assertThat(barbeiroDe(tarde)).isEqualTo(cenario.bruno);
    }

    @Test
    void jornadaNovaMexeSoNosQueSaemDaJanela() throws Exception {
        long manha = corteDaAna(cenario.cliente(), "10:00");
        long tarde = corteDaAna(cenario.cliente(), "15:00");
        List<Map<String, Object>> soManha = new ArrayList<>();
        for (int dia = 1; dia <= 6; dia++) {
            soManha.add(Map.of("diaSemana", dia, "inicio", "09:00", "fim", "12:00"));
        }

        JsonNode previa =
                cenario.apoio.corpo(
                        cenario.apoio.post(
                                admin,
                                "/v1/barbeiros/" + cenario.ana + "/jornada/previa",
                                soManha));
        MockHttpServletResponse salva =
                cenario.apoio.put(
                        admin,
                        "/v1/barbeiros/" + cenario.ana + "/jornada?idsPrevia=" + tarde,
                        soManha);

        assertThat(previa.size()).isEqualTo(1);
        assertThat(previa.get(0).get("agendamentoId").asLong()).isEqualTo(tarde);
        assertThat(salva.getStatus()).isEqualTo(200);
        assertThat(barbeiroDe(manha)).isEqualTo(cenario.ana);
        assertThat(barbeiroDe(tarde)).isEqualTo(cenario.bruno);
    }

    @Test
    void semAfetadosPassaDiretoEPreviaDesatualizadaNaoAplica() throws Exception {
        assertThat(
                        cenario.apoio
                                .post(
                                        admin,
                                        "/v1/barbeiros/" + cenario.bruno + "/realocacao",
                                        Map.of("unidadeId", outraUnidade))
                                .getStatus())
                .isEqualTo(200);

        long primeiro = corteDaAna(cenario.cliente(), "10:00");
        long segundo = corteDaAna(cenario.cliente(), "11:00");

        MockHttpServletResponse desatualizada = realocarAna(List.of(primeiro));

        assertThat(desatualizada.getStatus()).isEqualTo(422);
        assertThat(cenario.apoio.corpo(desatualizada).get("afetados").size()).isEqualTo(2);
        assertThat(unidadeDaAna()).isEqualTo(cenario.unidade);
        assertThat(barbeiroDe(primeiro)).isEqualTo(cenario.ana);
        assertThat(barbeiroDe(segundo)).isEqualTo(cenario.ana);
    }

    @Test
    void redistribuiMesmoAMenosDeUmaHoraDoInicio() throws Exception {
        long agendamento =
                cenario.id(cenario.agendar(cenario.cliente().token(), HOJE, "11:15", cenario.ana));
        relogio.avancar(Duration.ofMinutes(30));
        admin = cenario.equipe("ADMIN");

        assertThat(inativar(cenario.ana, List.of(agendamento)).getStatus()).isEqualTo(200);

        assertThat(barbeiroDe(agendamento)).isEqualTo(cenario.bruno);
    }

    private long corteDaAna(CenarioDaAgenda.Cliente cliente, String hora) throws Exception {
        return cenario.id(cenario.agendar(cliente.token(), SEGUNDA, hora, cenario.ana));
    }

    private MockHttpServletResponse realocarAna(List<Long> idsPrevia) throws Exception {
        return cenario.apoio.post(
                admin,
                "/v1/barbeiros/" + cenario.ana + "/realocacao" + query(idsPrevia),
                Map.of("unidadeId", outraUnidade));
    }

    private MockHttpServletResponse inativar(long barbeiro, List<Long> idsPrevia) throws Exception {
        return cenario.apoio.post(
                admin, "/v1/barbeiros/" + barbeiro + "/inativacao" + query(idsPrevia), Map.of());
    }

    private static String query(List<Long> idsPrevia) {
        if (idsPrevia == null) {
            return "";
        }
        StringBuilder query = new StringBuilder();
        for (Long id : idsPrevia) {
            query.append(query.isEmpty() ? "?" : "&").append("idsPrevia=").append(id);
        }
        return query.toString();
    }

    private Long barbeiroDe(long agendamento) {
        return jdbc.queryForObject(
                "SELECT barbeiro_id FROM agendamento WHERE id = ?", Long.class, agendamento);
    }

    private long unidadeDaAna() {
        return jdbc.queryForObject(
                "SELECT unidade_id FROM barbeiro WHERE id = ?", Long.class, cenario.ana);
    }
}
