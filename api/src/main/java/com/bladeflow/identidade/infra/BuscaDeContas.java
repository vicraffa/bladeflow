package com.bladeflow.identidade.infra;

import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leituras de contato (nome e telefone) por id. A busca de clientes fica no {@code relatorio}
 * (ADR-0027).
 */
@Repository
public class BuscaDeContas {

    public record Linha(long usuarioId, String nome, String telefone) {}

    private final NamedParameterJdbcTemplate jdbc;

    BuscaDeContas(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Linha> porIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query(
                "SELECT id, nome, telefone FROM usuario WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", ids),
                (linha, n) -> new Linha(linha.getLong(1), linha.getString(2), linha.getString(3)));
    }
}
