package com.bladeflow.identidade.infra;

import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Leituras de contato (nome e telefone) por id e busca por nome ou telefone, por perfil. */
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

    /**
     * Contas com o perfil, não anonimizadas, cujo nome contém o texto (sem diferenciar maiúsculas
     * nem acentos) ou cujo telefone contém os dígitos.
     */
    public List<Linha> buscar(
            String perfil, String texto, String digitos, int pagina, int tamanho) {
        return jdbc.query(
                FILTRO_SELECT + " ORDER BY u.nome, u.id LIMIT :limite OFFSET :deslocamento",
                parametros(perfil, texto, digitos)
                        .addValue("limite", tamanho)
                        .addValue("deslocamento", (long) pagina * tamanho),
                (linha, n) -> new Linha(linha.getLong(1), linha.getString(2), linha.getString(3)));
    }

    public long contar(String perfil, String texto, String digitos) {
        Long total =
                jdbc.queryForObject(
                        "SELECT count(*) FROM (" + FILTRO_SELECT + ") encontrados",
                        parametros(perfil, texto, digitos),
                        Long.class);
        return total == null ? 0 : total;
    }

    private static final String FILTRO_SELECT =
            """
            SELECT u.id, u.nome, u.telefone
            FROM usuario u
            JOIN usuario_perfil p ON p.usuario_id = u.id AND p.perfil = :perfil
            WHERE u.anonimizado_em IS NULL
              AND (lower(unaccent(u.nome)) LIKE '%' || lower(unaccent(:texto)) || '%' ESCAPE '\\'
                   OR (:digitos <> '' AND u.telefone LIKE '%' || :digitos || '%'))
            """;

    private static MapSqlParameterSource parametros(String perfil, String texto, String digitos) {
        return new MapSqlParameterSource()
                .addValue("perfil", perfil)
                .addValue("texto", texto)
                .addValue("digitos", digitos);
    }
}
