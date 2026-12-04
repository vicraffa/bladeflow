package com.bladeflow.agenda;

import com.bladeflow.cadastro.ApoioDoCadastro;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Uma barbearia pronta para agendar, criada pela própria API do cadastro: unidade aberta de segunda
 * a sábado das 09:00 às 19:00, serviços Corte (30 min, R$ 40 ou 50) e Barba (15 min, R$ 25) e dois
 * barbeiros. O relógio de teste começa na sexta, 04/12/2026, 10:00 em São Paulo.
 *
 * <ul>
 *   <li>Ana: Corte R$ 40 e Barba R$ 25; jornada 09:00–12:00 e 13:00–18:00 (almoço fora);
 *   <li>Bruno: só Corte, R$ 50; jornada 09:00–19:00.
 * </ul>
 */
class CenarioDaAgenda {

    /** Segunda, 07/12/2026. */
    static final String SEGUNDA = "2026-12-07";

    /** Sexta, 04/12/2026: o dia de "hoje" no relógio de teste. */
    static final String HOJE = "2026-12-04";

    final ApoioDoCadastro apoio;
    final JdbcTemplate jdbc;
    private final MockMvc mvc;
    private final JsonMapper json;

    /** Renovável: o token vence em 15 min de relógio (testes que avançam o tempo). */
    String admin;

    final long unidade;
    final long corte;
    final long barba;
    final long ana;
    final long bruno;

    CenarioDaAgenda(
            MockMvc mvc, JsonMapper json, JdbcTemplate jdbc, PasswordEncoder senhas, int area)
            throws Exception {
        this.mvc = mvc;
        this.json = json;
        this.jdbc = jdbc;
        this.apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, area);
        this.admin = apoio.entrarComo("ADMIN");
        this.unidade = apoio.unidade(admin, "Unidade da agenda " + UUID.randomUUID());
        List<Map<String, Object>> semana = new ArrayList<>();
        for (int dia = 1; dia <= 6; dia++) {
            semana.add(Map.of("diaSemana", dia, "inicio", "09:00", "fim", "19:00"));
        }
        apoio.put(admin, "/v1/unidades/" + unidade + "/funcionamento", semana);
        this.corte = apoio.servico(admin, "Corte", 30, "40.00");
        this.barba = apoio.servico(admin, "Barba", 15, "25.00");
        this.ana = barbeiro("Ana");
        this.bruno = barbeiro("Bruno");
        servicos(ana, Map.of(corte, "40.00", barba, "25.00"));
        servicos(bruno, Map.of(corte, "50.00"));
        jornada(ana, List.of(new String[] {"09:00", "12:00"}, new String[] {"13:00", "18:00"}));
        jornada(bruno, List.<String[]>of(new String[] {"09:00", "19:00"}));
    }

    private long barbeiro(String nome) throws Exception {
        MockHttpServletResponse resposta =
                apoio.post(
                        admin,
                        "/v1/barbeiros",
                        Map.of("nome", nome, "telefone", apoio.telefone(), "unidadeId", unidade));
        return apoio.corpo(resposta).get("id").asLong();
    }

    void servicos(long barbeiro, Map<Long, String> precos) throws Exception {
        List<Map<String, Object>> lista = new ArrayList<>();
        precos.forEach((servico, preco) -> lista.add(Map.of("servicoId", servico, "preco", preco)));
        apoio.put(admin, "/v1/barbeiros/" + barbeiro + "/servicos", lista);
    }

    /** A mesma jornada de segunda a sábado. */
    void jornada(long barbeiro, List<String[]> faixas) throws Exception {
        List<Map<String, Object>> semana = new ArrayList<>();
        for (int dia = 1; dia <= 6; dia++) {
            for (String[] faixa : faixas) {
                semana.add(Map.of("diaSemana", dia, "inicio", faixa[0], "fim", faixa[1]));
            }
        }
        apoio.put(admin, "/v1/barbeiros/" + barbeiro + "/jornada", semana);
    }

    /** Conta de cliente com senha (pode entrar no app); devolve o token e o id do cliente. */
    record Cliente(String token, long id, String telefone) {}

    Cliente cliente() throws Exception {
        String telefone = apoio.telefone();
        long usuario = apoio.usuario(telefone, "CLIENTE");
        long id =
                jdbc.queryForObject(
                        "INSERT INTO cliente (usuario_id) VALUES (?) RETURNING id",
                        Long.class,
                        usuario);
        return new Cliente(apoio.token(telefone), id, telefone);
    }

    /** Usuário da equipe com o perfil (ex.: ATENDENTE), logado pelo app (canal APP). */
    String equipe(String perfil) throws Exception {
        return apoio.entrarComo(perfil);
    }

    /** Sessão do painel: cookies de acesso e de CSRF, como o navegador (ADR-0015). */
    record SessaoPainel(Cookie acesso, Cookie csrf) {}

    SessaoPainel painel(String... perfis) throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, perfis);
        MockHttpServletResponse login =
                mvc.perform(
                                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                        .post("/v1/auth/login")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsString(
                                                        Map.of(
                                                                "telefone",
                                                                telefone,
                                                                "senha",
                                                                ApoioDoCadastro.SENHA,
                                                                "canal",
                                                                "PAINEL"))))
                        .andReturn()
                        .getResponse();
        return new SessaoPainel(cookie(login, "bf_acesso"), cookie(login, "XSRF-TOKEN"));
    }

    MockHttpServletResponse agendarPeloPainel(
            SessaoPainel sessao, String data, String hora, Long barbeiro, Long clienteId)
            throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("unidadeId", unidade);
        corpo.put("servicoIds", List.of(corte));
        corpo.put("barbeiroId", barbeiro);
        corpo.put("inicio", data + "T" + hora + ":00-03:00");
        corpo.put("clienteId", clienteId);
        return mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/v1/agendamentos")
                                .cookie(sessao.acesso(), sessao.csrf())
                                .header("X-XSRF-TOKEN", sessao.csrf().getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(corpo)))
                .andReturn()
                .getResponse();
    }

    MockHttpServletResponse getPeloPainel(SessaoPainel sessao, String rota) throws Exception {
        return mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        rota)
                                .cookie(sessao.acesso()))
                .andReturn()
                .getResponse();
    }

    private static Cookie cookie(MockHttpServletResponse resposta, String nome) {
        return resposta.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(c -> c.startsWith(nome + "="))
                .map(c -> new Cookie(nome, c.substring(nome.length() + 1, c.indexOf(';'))))
                .findFirst()
                .orElseThrow(() -> new AssertionError("sem o cookie " + nome));
    }

    /** Conta com senha que vira o barbeiro da unidade; devolve o token e o id do barbeiro. */
    record BarbeiroLogado(String token, long id) {}

    BarbeiroLogado barbeiroLogado(String nome) throws Exception {
        String telefone = apoio.telefone();
        apoio.usuario(telefone, "BARBEIRO");
        long id =
                apoio.corpo(
                                apoio.post(
                                        admin,
                                        "/v1/barbeiros",
                                        Map.of(
                                                "nome",
                                                nome,
                                                "telefone",
                                                telefone,
                                                "unidadeId",
                                                unidade)))
                        .get("id")
                        .asLong();
        servicos(id, Map.of(corte, "45.00"));
        jornada(id, List.<String[]>of(new String[] {"09:00", "19:00"}));
        return new BarbeiroLogado(apoio.token(telefone), id);
    }

    MockHttpServletResponse disponibilidade(
            String token, String data, List<Long> servicos, Long barbeiro) throws Exception {
        StringBuilder rota =
                new StringBuilder("/v1/unidades/" + unidade + "/disponibilidade?data=" + data);
        servicos.forEach(s -> rota.append("&servicoIds=").append(s));
        if (barbeiro != null) {
            rota.append("&barbeiroId=").append(barbeiro);
        }
        return apoio.get(token, rota.toString());
    }

    /** Horários livres ("HH:mm") da resposta de disponibilidade. */
    List<String> horas(MockHttpServletResponse resposta) throws Exception {
        return apoio.corpo(resposta)
                .get("horarios")
                .valueStream()
                .map(h -> h.get("inicio").asString().substring(11, 16))
                .toList();
    }

    JsonNode horario(MockHttpServletResponse resposta, String hora) throws Exception {
        return apoio.corpo(resposta)
                .get("horarios")
                .valueStream()
                .filter(h -> h.get("inicio").asString().substring(11, 16).equals(hora))
                .findFirst()
                .orElseThrow(() -> new AssertionError("horário " + hora + " não está livre"));
    }

    /** POST /v1/agendamentos. {@code barbeiro} nulo = qualquer um; {@code chave} opcional. */
    MockHttpServletResponse agendar(
            String token,
            String data,
            String hora,
            List<Long> servicos,
            Long barbeiro,
            Long clienteId,
            String chave)
            throws Exception {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("unidadeId", unidade);
        corpo.put("servicoIds", servicos);
        corpo.put("barbeiroId", barbeiro);
        corpo.put("inicio", data + "T" + hora + ":00-03:00");
        corpo.put("clienteId", clienteId);
        var pedido =
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                "/v1/agendamentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(corpo));
        if (chave != null) {
            pedido.header("Idempotency-Key", chave);
        }
        return mvc.perform(pedido).andReturn().getResponse();
    }

    MockHttpServletResponse agendar(String token, String data, String hora, long barbeiro)
            throws Exception {
        return agendar(token, data, hora, List.of(corte), barbeiro, null, null);
    }

    int agendamentosAtivos(long barbeiro) {
        return apoio.contar(
                "SELECT count(*) FROM agendamento WHERE barbeiro_id = ? AND status = 'AGENDADO'",
                barbeiro);
    }

    /** PATCH com o token (Bearer). */
    MockHttpServletResponse patch(String token, String rota, Object corpo) throws Exception {
        return mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                                        rota)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(corpo)))
                .andReturn()
                .getResponse();
    }

    /** POST pela sessão do painel (cookies e CSRF). */
    MockHttpServletResponse postPeloPainel(SessaoPainel sessao, String rota, Object corpo)
            throws Exception {
        return mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        rota)
                                .cookie(sessao.acesso(), sessao.csrf())
                                .header("X-XSRF-TOKEN", sessao.csrf().getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(corpo)))
                .andReturn()
                .getResponse();
    }

    /** Corpo de encaixe com um Corte (30 min) para o barbeiro. */
    Map<String, Object> encaixe(
            String data, String hora, long barbeiro, long clienteId, boolean confirmo) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("unidadeId", unidade);
        corpo.put("servicoIds", List.of(corte));
        corpo.put("barbeiroId", barbeiro);
        corpo.put("inicio", data + "T" + hora + ":00-03:00");
        corpo.put("clienteId", clienteId);
        corpo.put("encaixe", true);
        corpo.put("confirmoEncaixe", confirmo);
        return corpo;
    }

    long id(MockHttpServletResponse resposta) throws Exception {
        if (resposta.getStatus() != 201) {
            throw new AssertionError(
                    "esperava 201, veio "
                            + resposta.getStatus()
                            + ": "
                            + resposta.getContentAsString());
        }
        return apoio.corpo(resposta).get("id").asLong();
    }

    String status(long agendamento) {
        return jdbc.queryForObject(
                "SELECT status FROM agendamento WHERE id = ?", String.class, agendamento);
    }

    int auditorias(long agendamento, String acao) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM auditoria WHERE entidade = 'agendamento' AND entidade_id = ?"
                        + " AND acao = ?",
                Integer.class,
                agendamento,
                acao);
    }
}
