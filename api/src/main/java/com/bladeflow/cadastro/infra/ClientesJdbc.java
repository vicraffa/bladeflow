package com.bladeflow.cadastro.infra;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Linha de {@code cliente}: o vínculo da conta com a barbearia (SPEC 5). */
@Repository
public class ClientesJdbc {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    ClientesJdbc(JdbcTemplate jdbc, NamedParameterJdbcTemplate nomeado) {
        this.jdbc = jdbc;
        this.nomeado = nomeado;
    }

    /** Cria o cliente da conta, se ainda não existe, e devolve o id e se foi criado agora. */
    public record Garantido(long clienteId, boolean criado) {}

    public Garantido garantir(long usuarioId) {
        List<Long> criado =
                jdbc.queryForList(
                        "INSERT INTO cliente (usuario_id) VALUES (?) ON CONFLICT (usuario_id) DO"
                                + " NOTHING RETURNING id",
                        Long.class,
                        usuarioId);
        if (!criado.isEmpty()) {
            return new Garantido(criado.getFirst(), true);
        }
        return new Garantido(porUsuario(usuarioId).orElseThrow(), false);
    }

    public Optional<Long> porUsuario(long usuarioId) {
        return jdbc
                .queryForList("SELECT id FROM cliente WHERE usuario_id = ?", Long.class, usuarioId)
                .stream()
                .findFirst();
    }

    /** id do cliente → id do usuário. */
    public Map<Long, Long> usuarios(Collection<Long> clienteIds) {
        Map<Long, Long> mapa = new HashMap<>();
        if (clienteIds.isEmpty()) {
            return mapa;
        }
        nomeado.query(
                "SELECT id, usuario_id FROM cliente WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", clienteIds),
                linha -> {
                    mapa.put(linha.getLong(1), linha.getLong(2));
                });
        return mapa;
    }

    /** id do usuário → id do cliente. */
    public Map<Long, Long> porUsuarios(Collection<Long> usuarioIds) {
        Map<Long, Long> mapa = new HashMap<>();
        if (usuarioIds.isEmpty()) {
            return mapa;
        }
        nomeado.query(
                "SELECT usuario_id, id FROM cliente WHERE usuario_id IN (:ids)",
                new MapSqlParameterSource("ids", usuarioIds),
                linha -> {
                    mapa.put(linha.getLong(1), linha.getLong(2));
                });
        return mapa;
    }

    /** Trava o cliente até o fim da transação: vem antes da trava dos barbeiros (SPEC 6.2). */
    public boolean travar(long clienteId) {
        return !jdbc.queryForList(
                        "SELECT id FROM cliente WHERE id = ? FOR UPDATE", Long.class, clienteId)
                .isEmpty();
    }
}
