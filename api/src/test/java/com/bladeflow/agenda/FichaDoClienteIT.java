package com.bladeflow.agenda;

import static com.bladeflow.agenda.CenarioDaAgenda.SEGUNDA;
import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.identidade.CanalDeTeste;
import java.util.HashMap;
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
 * Lista e ficha do cliente na recepção (painel-v1, rodada 3; ADR-0027): resumo da assinatura e dos
 * atendimentos, filtro, edição, histórico, ciclos com pagamento e autorização. Relógio: sexta
 * 04/12/2026 10:00.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class, CanalDeTeste.Config.class})
class FichaDoClienteIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JsonMapper json;
    @Autowired PasswordEncoder senhas;
    @Autowired RelogioDeTeste relogio;

    private CenarioDaAgenda cenario;
    private AssinaturaDoCenario assinatura;
    private String atendente;
    private String marca;
    private CenarioDaAgenda.SessaoPainel recepcao;

    @BeforeEach
    void preparar() throws Exception {
        relogio.reiniciar();
        cenario = new CenarioDaAgenda(mvc, json, jdbc, senhas, 35);
        assinatura = new AssinaturaDoCenario(cenario);
        atendente = cenario.equipe("ATENDENTE");
        recepcao = cenario.painel("ATENDENTE");
        // Seis letras derivadas do UUID: filtrar só a-f às vezes deixava menos de seis.
        marca =
                "Fx"
                        + UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                .chars()
                                .limit(6)
                                .mapToObj(
                                        c -> String.valueOf((char) ('a' + Character.digit(c, 16))))
                                .collect(java.util.stream.Collectors.joining());
    }

    @Test
    void listaTrazAssinaturaAtendimentosEFiltra() throws Exception {
        CenarioDaAgenda.Cliente assinante = clienteChamado("Assinante");
        CenarioDaAgenda.Cliente avulso = clienteChamado("Avulso");
        CenarioDaAgenda.Cliente expirado = clienteChamado("Expirado");
        long ativa = assinatura.contratar(assinante.id(), 2, 3);
        long antiga = assinatura.contratar(expirado.id(), 2, 3);
        // Ciclo já terminado e status ainda ATIVA (o job não rodou): conta como expirada.
        jdbc.update(
                "UPDATE ciclo_assinatura SET inicio = DATE '2026-10-01', fim = DATE '2026-11-01'"
                        + " WHERE assinatura_id = ?",
                antiga);
        long feito = agendar("10:00", cenario.ana, avulso.id());
        agendar("14:00", cenario.ana, avulso.id());
        jdbc.update("UPDATE agendamento SET status = 'CONCLUIDO' WHERE id = ?", feito);

        JsonNode todos = lista("busca=" + marca);
        JsonNode com = lista("busca=" + marca + "&assinatura=COM");
        JsonNode sem = lista("busca=" + marca + "&assinatura=SEM");
        JsonNode expiradas = lista("busca=" + marca + "&assinatura=EXPIRADA");

        assertThat(todos.get("total").asLong()).isEqualTo(3);
        assertThat(nomes(com)).containsExactly(marca + " Assinante");
        assertThat(nomes(sem)).containsExactly(marca + " Avulso");
        assertThat(nomes(expiradas)).containsExactly(marca + " Expirado");
        JsonNode a = com.get("itens").get(0);
        assertThat(a.get("acessoAoApp").asBoolean()).isTrue();
        assertThat(a.get("assinatura").get("id").asLong()).isEqualTo(ativa);
        assertThat(a.get("assinatura").get("situacao").asString()).isEqualTo("A_VENCER");
        assertThat(a.get("assinatura").get("validoAte").asString()).isEqualTo("2027-01-03");
        assertThat(expiradas.get("itens").get(0).get("assinatura").get("situacao").asString())
                .isEqualTo("EXPIRADA");
        JsonNode b = sem.get("itens").get(0);
        assertThat(b.get("assinatura").isNull()).isTrue();
        assertThat(b.get("ultimoAtendimento").asString()).isEqualTo("2026-12-07T13:00:00Z");
        assertThat(b.get("proximoAgendamento").asString()).isEqualTo("2026-12-07T17:00:00Z");
    }

    @Test
    void buscaVaziaListaTodosPaginadoEBuscaCurtaRecusa() throws Exception {
        clienteChamado("Um");
        clienteChamado("Dois");

        JsonNode pagina = lista("tamanho=1");

        assertThat(pagina.get("total").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(pagina.get("itens").size()).isEqualTo(1);
        assertThat(cenario.apoio.get(atendente, "/v1/clientes?busca=ab").getStatus())
                .isEqualTo(400);
    }

    @Test
    void fichaMostraDadosEAEdicaoCorrigeNomeEObservacoes() throws Exception {
        long rapido =
                cenario.apoio
                        .corpo(
                                cenario.apoio.post(
                                        atendente,
                                        "/v1/clientes",
                                        Map.of(
                                                "nome",
                                                marca + " Rápido",
                                                "telefone",
                                                cenario.apoio.telefone())))
                        .get("cliente")
                        .get("id")
                        .asLong();
        int auditoriasAntes = cenario.apoio.contar("SELECT count(*) FROM auditoria");

        assertThat(
                        cenario.patch(
                                        atendente,
                                        "/v1/clientes/" + rapido,
                                        Map.of(
                                                "nome",
                                                "  " + marca + " Corrigido ",
                                                "observacoes",
                                                " Prefere máquina 2 "))
                                .getStatus())
                .isEqualTo(204);
        JsonNode ficha =
                cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/clientes/" + rapido));

        assertThat(ficha.get("nome").asString()).isEqualTo(marca + " Corrigido");
        assertThat(ficha.get("observacoes").asString()).isEqualTo("Prefere máquina 2");
        assertThat(ficha.get("acessoAoApp").asBoolean()).isFalse();
        assertThat(ficha.get("assinatura").isNull()).isTrue();
        // Observações ficam fora da auditoria (CLAUDE.md: sem dado pessoal nos snapshots).
        assertThat(cenario.apoio.contar("SELECT count(*) FROM auditoria"))
                .isEqualTo(auditoriasAntes);

        Map<String, Object> apaga = new HashMap<>();
        apaga.put("observacoes", "   ");
        assertThat(cenario.patch(atendente, "/v1/clientes/" + rapido, apaga).getStatus())
                .isEqualTo(204);
        JsonNode depois =
                cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/clientes/" + rapido));
        assertThat(depois.get("observacoes").isNull()).isTrue();
        assertThat(depois.get("nome").asString()).isEqualTo(marca + " Corrigido");

        assertThat(
                        cenario.patch(
                                        atendente,
                                        "/v1/clientes/" + rapido,
                                        Map.of("observacoes", "x".repeat(501)))
                                .getStatus())
                .isEqualTo(400);
        assertThat(
                        cenario.patch(atendente, "/v1/clientes/" + rapido, Map.of("nome", " "))
                                .getStatus())
                .isEqualTo(400);
        assertThat(
                        cenario.patch(atendente, "/v1/clientes/999999999", Map.of("nome", "X"))
                                .getStatus())
                .isEqualTo(404);
        assertThat(cenario.apoio.get(atendente, "/v1/clientes/999999999").getStatus())
                .isEqualTo(404);
    }

    @Test
    void historicoDoClienteDoMaisRecenteAoMaisAntigo() throws Exception {
        CenarioDaAgenda.Cliente cliente = clienteChamado("Histórico");
        long primeiro = agendar("10:00", cenario.ana, cliente.id());
        long segundo = agendar("15:00", cenario.bruno, cliente.id());

        JsonNode historico =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente, "/v1/clientes/" + cliente.id() + "/agendamentos"));
        JsonNode primeiraPagina =
                cenario.apoio.corpo(
                        cenario.apoio.get(
                                atendente,
                                "/v1/clientes/" + cliente.id() + "/agendamentos?tamanho=1"));

        assertThat(historico.get("total").asLong()).isEqualTo(2);
        assertThat(historico.get("itens").valueStream().map(i -> i.get("id").asLong()))
                .containsExactly(segundo, primeiro);
        assertThat(primeiraPagina.get("itens").size()).isEqualTo(1);
        assertThat(cenario.apoio.get(atendente, "/v1/clientes/999999999/agendamentos").getStatus())
                .isEqualTo(404);
    }

    @Test
    void ciclosEDetalheTrazemOPagamentoDoCiclo() throws Exception {
        CenarioDaAgenda.Cliente cliente = clienteChamado("Ciclos");
        long id = assinatura.contratar(cliente.id(), 2, 3);
        long pagamento =
                jdbc.queryForObject(
                        "SELECT p.id FROM pagamento p JOIN ciclo_assinatura c ON c.id = p.ciclo_assinatura_id"
                                + " WHERE c.assinatura_id = ?",
                        Long.class,
                        id);

        JsonNode ciclos =
                cenario.apoio.corpo(
                        cenario.apoio.get(atendente, "/v1/assinaturas/" + id + "/ciclos"));
        JsonNode detalhe =
                cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/assinaturas/" + id));

        assertThat(ciclos.size()).isEqualTo(1);
        JsonNode pago = ciclos.get(0).get("pagamento");
        assertThat(pago.get("id").asLong()).isEqualTo(pagamento);
        assertThat(pago.get("forma").asString()).isEqualTo("PIX");
        assertThat(pago.get("valor").asString()).isEqualTo("99.90");
        assertThat(pago.get("gorjeta").asString()).isEqualTo("0.00");
        assertThat(ciclos.get(0).get("saldos").size()).isEqualTo(2);
        assertThat(detalhe.get("cicloAtual").get("pagamento").get("id").asLong())
                .isEqualTo(pagamento);
        assertThat(cenario.apoio.get(atendente, "/v1/assinaturas/999999999/ciclos").getStatus())
                .isEqualTo(404);
    }

    @Test
    void barbeiroEClienteNaoVeemNemEditamClientes() throws Exception {
        CenarioDaAgenda.Cliente cliente = clienteChamado("Protegido");
        long id = assinatura.contratar(cliente.id(), 2, 3);
        String barbeiro = cenario.equipe("BARBEIRO");

        for (String token : List.of(barbeiro, cliente.token())) {
            assertThat(cenario.apoio.get(token, "/v1/clientes").getStatus()).isEqualTo(403);
            assertThat(cenario.apoio.get(token, "/v1/clientes/" + cliente.id()).getStatus())
                    .isEqualTo(403);
            assertThat(
                            cenario.apoio
                                    .get(token, "/v1/clientes/" + cliente.id() + "/agendamentos")
                                    .getStatus())
                    .isEqualTo(403);
            assertThat(
                            cenario.patch(
                                            token,
                                            "/v1/clientes/" + cliente.id(),
                                            Map.of("nome", "X"))
                                    .getStatus())
                    .isEqualTo(403);
            assertThat(cenario.apoio.get(token, "/v1/assinaturas/" + id + "/ciclos").getStatus())
                    .isEqualTo(403);
        }
    }

    private long agendar(String hora, long barbeiro, long clienteId) throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("unidadeId", cenario.unidade);
        corpo.put("servicoIds", List.of(cenario.corte));
        corpo.put("barbeiroId", barbeiro);
        corpo.put("inicio", SEGUNDA + "T" + hora + ":00-03:00");
        corpo.put("clienteId", clienteId);
        return cenario.id(cenario.postPeloPainel(recepcao, "/v1/agendamentos", corpo));
    }

    private CenarioDaAgenda.Cliente clienteChamado(String nome) throws Exception {
        CenarioDaAgenda.Cliente cliente = cenario.cliente();
        jdbc.update(
                "UPDATE usuario SET nome = ? WHERE id = (SELECT usuario_id FROM cliente WHERE id = ?)",
                marca + " " + nome,
                cliente.id());
        return cliente;
    }

    private JsonNode lista(String consulta) throws Exception {
        return cenario.apoio.corpo(cenario.apoio.get(atendente, "/v1/clientes?" + consulta));
    }

    private static List<String> nomes(JsonNode pagina) {
        return pagina.get("itens").valueStream().map(i -> i.get("nome").asString()).toList();
    }
}
