package com.bladeflow.agenda;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Plano e assinatura para os testes de crédito na agenda (P38). Corte por ciclo; barba ilimitada.
 */
class AssinaturaDoCenario {

    private final CenarioDaAgenda cenario;

    AssinaturaDoCenario(CenarioDaAgenda cenario) {
        this.cenario = cenario;
    }

    /**
     * @return o id da assinatura contratada hoje (ciclo de 04/12 a 04/01)
     */
    long contratar(long clienteId, int cortesPorCiclo, int maxFuturos) throws Exception {
        Map<String, Object> barba = new HashMap<>();
        barba.put("servicoId", cenario.barba);
        barba.put("quantidadePorCiclo", null);
        long plano =
                cenario.apoio
                        .corpo(
                                cenario.apoio.post(
                                        cenario.admin,
                                        "/v1/planos",
                                        Map.of(
                                                "nome",
                                                "Plano " + UUID.randomUUID(),
                                                "preco",
                                                "99.90",
                                                "duracaoMeses",
                                                1,
                                                "maxAgendamentosFuturos",
                                                maxFuturos,
                                                "itens",
                                                List.of(
                                                        Map.of(
                                                                "servicoId",
                                                                cenario.corte,
                                                                "quantidadePorCiclo",
                                                                cortesPorCiclo),
                                                        barba))))
                        .get("id")
                        .asLong();
        return cenario.apoio
                .corpo(
                        cenario.apoio.post(
                                cenario.admin,
                                "/v1/assinaturas",
                                Map.of(
                                        "clienteId",
                                        clienteId,
                                        "planoId",
                                        plano,
                                        "unidadeId",
                                        cenario.unidade,
                                        "forma",
                                        "PIX")))
                .get("id")
                .asLong();
    }

    int usada(long clienteId, long servico) {
        return cenario.jdbc.queryForObject(
                """
                SELECT s.quantidade_usada FROM saldo_ciclo s
                JOIN ciclo_assinatura c ON c.id = s.ciclo_id
                JOIN assinatura a ON a.id = c.assinatura_id
                WHERE a.cliente_id = ? AND s.servico_id = ? AND c.numero = 1
                """,
                Integer.class,
                clienteId,
                servico);
    }
}
