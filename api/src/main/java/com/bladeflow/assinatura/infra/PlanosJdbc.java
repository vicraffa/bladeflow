package com.bladeflow.assinatura.infra;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Planos e itens (SPEC 4.4). Os itens são gravados por inteiro a cada edição. */
@Repository
public class PlanosJdbc {

    /** {@code quantidadePorCiclo} nulo = ilimitado. */
    public record Item(long servicoId, Integer quantidadePorCiclo) {}

    public record Plano(
            long id,
            String nome,
            BigDecimal preco,
            int duracaoMeses,
            int maxAgendamentosFuturos,
            boolean ativo,
            List<Item> itens) {}

    public record Dados(
            String nome, BigDecimal preco, int duracaoMeses, int maxAgendamentosFuturos) {}

    private final JdbcTemplate jdbc;

    PlanosJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Plano> listar(boolean comInativos) {
        List<Plano> planos =
                jdbc.query(
                        "SELECT id, nome, preco, duracao_meses, max_agendamentos_futuros, ativo"
                                + " FROM plano"
                                + (comInativos ? "" : " WHERE ativo")
                                + " ORDER BY nome, id",
                        (l, n) ->
                                new Plano(
                                        l.getLong(1),
                                        l.getString(2),
                                        l.getBigDecimal(3),
                                        l.getInt(4),
                                        l.getInt(5),
                                        l.getBoolean(6),
                                        List.of()));
        Map<Long, List<Item>> itens = itens();
        return planos.stream()
                .map(p ->
                        new Plano(
                                p.id(),
                                p.nome(),
                                p.preco(),
                                p.duracaoMeses(),
                                p.maxAgendamentosFuturos(),
                                p.ativo(),
                                itens.getOrDefault(p.id(), List.of())))
                .toList();
    }

    public Optional<Plano> porId(long id) {
        return listar(true).stream().filter(p -> p.id() == id).findFirst();
    }

    public long criar(Dados dados) {
        return jdbc.queryForObject(
                "INSERT INTO plano (nome, preco, duracao_meses, max_agendamentos_futuros)"
                        + " VALUES (?, ?, ?, ?) RETURNING id",
                Long.class,
                dados.nome(),
                dados.preco(),
                dados.duracaoMeses(),
                dados.maxAgendamentosFuturos());
    }

    public int atualizar(long id, Dados dados) {
        return jdbc.update(
                "UPDATE plano SET nome = ?, preco = ?, duracao_meses = ?,"
                        + " max_agendamentos_futuros = ? WHERE id = ?",
                dados.nome(),
                dados.preco(),
                dados.duracaoMeses(),
                dados.maxAgendamentosFuturos(),
                id);
    }

    public void substituirItens(long planoId, List<Item> itens) {
        jdbc.update("DELETE FROM plano_item WHERE plano_id = ?", planoId);
        for (Item item : itens) {
            jdbc.update(
                    "INSERT INTO plano_item (plano_id, servico_id, quantidade_por_ciclo)"
                            + " VALUES (?, ?, ?)",
                    planoId,
                    item.servicoId(),
                    item.quantidadePorCiclo());
        }
    }

    /** Transição condicional (ADR-0012): 1 se mudou. */
    public int mudarAtivacao(long id, boolean ativo) {
        return jdbc.update(
                "UPDATE plano SET ativo = ? WHERE id = ? AND ativo <> ?", ativo, id, ativo);
    }

    public boolean travar(long id) {
        return !jdbc.queryForList("SELECT id FROM plano WHERE id = ? FOR UPDATE", Long.class, id)
                .isEmpty();
    }

    private Map<Long, List<Item>> itens() {
        Map<Long, List<Item>> porPlano = new HashMap<>();
        jdbc.query(
                "SELECT plano_id, servico_id, quantidade_por_ciclo FROM plano_item ORDER BY id",
                (org.springframework.jdbc.core.RowCallbackHandler)
                        l ->
                                porPlano.computeIfAbsent(l.getLong(1), k -> new ArrayList<>())
                                        .add(
                                                new Item(
                                                        l.getLong(2),
                                                        l.getObject(3, Integer.class))));
        return porPlano;
    }
}
