package com.bladeflow.assinatura;

import com.bladeflow.cadastro.ApoioDoCadastro;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cenário das assinaturas: uma unidade, Corte e Barba, e o plano "Mensal" (R$ 99,90, 1 mês, 4
 * cortes, barba ilimitada, até 2 agendamentos futuros). Relógio de teste: sexta 04/12/2026 10:00.
 */
class CenarioDaAssinatura {

    record Cliente(long id, String telefone) {}

    final ApoioDoCadastro apoio;
    final JdbcTemplate jdbc;
    String admin;
    final long unidade;
    final long corte;
    final long barba;
    final long plano;

    CenarioDaAssinatura(
            MockMvc mvc, JsonMapper json, JdbcTemplate jdbc, PasswordEncoder senhas, int area)
            throws Exception {
        this.jdbc = jdbc;
        this.apoio = new ApoioDoCadastro(mvc, json, jdbc, senhas, area);
        this.admin = apoio.entrarComo("ADMIN");
        this.unidade = apoio.unidade(admin, "Unidade " + UUID.randomUUID());
        this.corte = apoio.servico(admin, "Corte", 30, "40.00");
        this.barba = apoio.servico(admin, "Barba", 15, "25.00");
        this.plano = plano("Mensal " + UUID.randomUUID(), "99.90", 1);
    }

    long plano(String nome, String preco, int meses) throws Exception {
        return apoio.corpo(apoio.post(admin, "/v1/planos", corpoDoPlano(nome, preco, meses)))
                .get("id")
                .asLong();
    }

    Map<String, Object> corpoDoPlano(String nome, String preco, int meses) {
        Map<String, Object> ilimitada = new HashMap<>();
        ilimitada.put("servicoId", barba);
        ilimitada.put("quantidadePorCiclo", null);
        return Map.of(
                "nome", nome,
                "preco", preco,
                "duracaoMeses", meses,
                "maxAgendamentosFuturos", 2,
                "itens", List.of(Map.of("servicoId", corte, "quantidadePorCiclo", 4), ilimitada));
    }

    Cliente cliente() {
        String telefone = apoio.telefone();
        long usuario = apoio.usuario(telefone, "CLIENTE");
        long id =
                jdbc.queryForObject(
                        "INSERT INTO cliente (usuario_id) VALUES (?) RETURNING id",
                        Long.class,
                        usuario);
        return new Cliente(id, telefone);
    }

    MockHttpServletResponse contratar(String token, long cliente, String chave) throws Exception {
        return apoio.enviarComChave(
                token,
                "/v1/assinaturas",
                Map.of(
                        "clienteId",
                        cliente,
                        "planoId",
                        plano,
                        "unidadeId",
                        unidade,
                        "forma",
                        "PIX"),
                chave);
    }

    MockHttpServletResponse renovar(String token, long assinatura, int numeroCiclo)
            throws Exception {
        return apoio.post(
                token,
                "/v1/assinaturas/" + assinatura + "/renovacao",
                Map.of("numeroCiclo", numeroCiclo, "unidadeId", unidade, "forma", "DINHEIRO"));
    }

    long id(MockHttpServletResponse resposta) throws Exception {
        if (resposta.getStatus() / 100 != 2) {
            throw new AssertionError(
                    "esperava 2xx, veio "
                            + resposta.getStatus()
                            + ": "
                            + resposta.getContentAsString());
        }
        return apoio.corpo(resposta).get("id").asLong();
    }

    /** O relógio andou: o token de acesso vence em minutos, então o admin entra de novo. */
    void entrarDeNovo() throws Exception {
        admin = apoio.entrarComo("ADMIN");
    }

    String status(long assinatura) {
        return jdbc.queryForObject(
                "SELECT status FROM assinatura WHERE id = ?", String.class, assinatura);
    }
}
