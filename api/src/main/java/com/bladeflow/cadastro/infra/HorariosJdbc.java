package com.bladeflow.cadastro.infra;

import com.bladeflow.cadastro.dominio.Intervalo;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Listas do cadastro gravadas por inteiro (ADR-0018): funcionamento, jornada e serviços do
 * barbeiro, mais as exceções de funcionamento. Quem chama trava a unidade ou o barbeiro antes.
 */
@Repository
public class HorariosJdbc {

    /** Exceção de um dia: {@code abre} e {@code fecha} nulos = fechado. */
    public record Excecao(LocalDate data, LocalTime abre, LocalTime fecha, String motivo) {}

    /** Serviço que o barbeiro faz, com o preço dele. */
    public record ServicoDoBarbeiro(
            long barbeiroId,
            long servicoId,
            String nome,
            int duracaoMinutos,
            BigDecimal preco,
            boolean servicoAtivo) {}

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    HorariosJdbc(JdbcTemplate jdbc, NamedParameterJdbcTemplate nomeado) {
        this.jdbc = jdbc;
        this.nomeado = nomeado;
    }

    // ---------------------------------------------------------------- funcionamento e jornada

    public List<Intervalo> funcionamento(long unidadeId) {
        return jdbc.query(
                "SELECT dia_semana, abre, fecha FROM horario_funcionamento WHERE unidade_id = ?"
                        + " ORDER BY dia_semana, abre",
                (linha, n) ->
                        new Intervalo(
                                linha.getInt(1),
                                linha.getObject(2, LocalTime.class),
                                linha.getObject(3, LocalTime.class)),
                unidadeId);
    }

    /** Funcionamento de várias unidades numa consulta só (lista de unidades). */
    public Map<Long, List<Intervalo>> funcionamentos(Collection<Long> unidadeIds) {
        if (unidadeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Intervalo>> porUnidade = new HashMap<>();
        nomeado.query(
                """
                SELECT unidade_id, dia_semana, abre, fecha FROM horario_funcionamento
                WHERE unidade_id IN (:ids)
                ORDER BY unidade_id, dia_semana, abre
                """,
                new MapSqlParameterSource("ids", unidadeIds),
                (RowCallbackHandler)
                        linha ->
                                porUnidade
                                        .computeIfAbsent(linha.getLong(1), id -> new ArrayList<>())
                                        .add(
                                                new Intervalo(
                                                        linha.getInt(2),
                                                        linha.getObject(3, LocalTime.class),
                                                        linha.getObject(4, LocalTime.class))));
        return porUnidade;
    }

    public void substituirFuncionamento(long unidadeId, List<Intervalo> semana) {
        jdbc.update("DELETE FROM horario_funcionamento WHERE unidade_id = ?", unidadeId);
        for (Intervalo intervalo : semana) {
            jdbc.update(
                    "INSERT INTO horario_funcionamento (unidade_id, dia_semana, abre, fecha)"
                            + " VALUES (?, ?, ?, ?)",
                    unidadeId,
                    intervalo.diaSemana(),
                    Time.valueOf(intervalo.inicio()),
                    Time.valueOf(intervalo.fim()));
        }
    }

    public List<Intervalo> jornada(long barbeiroId) {
        return jdbc.query(
                "SELECT dia_semana, inicio, fim FROM jornada_barbeiro WHERE barbeiro_id = ?"
                        + " ORDER BY dia_semana, inicio",
                (linha, n) ->
                        new Intervalo(
                                linha.getInt(1),
                                linha.getObject(2, LocalTime.class),
                                linha.getObject(3, LocalTime.class)),
                barbeiroId);
    }

    public void substituirJornada(long barbeiroId, List<Intervalo> semana) {
        jdbc.update("DELETE FROM jornada_barbeiro WHERE barbeiro_id = ?", barbeiroId);
        for (Intervalo intervalo : semana) {
            jdbc.update(
                    "INSERT INTO jornada_barbeiro (barbeiro_id, dia_semana, inicio, fim)"
                            + " VALUES (?, ?, ?, ?)",
                    barbeiroId,
                    intervalo.diaSemana(),
                    Time.valueOf(intervalo.inicio()),
                    Time.valueOf(intervalo.fim()));
        }
    }

    // ---------------------------------------------------------------- exceções

    public List<Excecao> excecoes(long unidadeId, LocalDate de, LocalDate ate) {
        return jdbc.query(
                "SELECT data, abre, fecha, motivo FROM excecao_funcionamento"
                        + " WHERE unidade_id = ? AND data BETWEEN ? AND ? ORDER BY data",
                (linha, n) ->
                        new Excecao(
                                linha.getObject(1, LocalDate.class),
                                linha.getObject(2, LocalTime.class),
                                linha.getObject(3, LocalTime.class),
                                linha.getString(4)),
                unidadeId,
                Date.valueOf(de),
                Date.valueOf(ate));
    }

    public Optional<Excecao> excecao(long unidadeId, LocalDate data) {
        return excecoes(unidadeId, data, data).stream().findFirst();
    }

    public void gravarExcecao(long unidadeId, Excecao excecao) {
        jdbc.update(
                """
                INSERT INTO excecao_funcionamento (unidade_id, data, abre, fecha, motivo)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (unidade_id, data)
                DO UPDATE SET abre = EXCLUDED.abre, fecha = EXCLUDED.fecha, motivo = EXCLUDED.motivo
                """,
                unidadeId,
                Date.valueOf(excecao.data()),
                excecao.abre() == null ? null : Time.valueOf(excecao.abre()),
                excecao.fecha() == null ? null : Time.valueOf(excecao.fecha()),
                excecao.motivo());
    }

    public int apagarExcecao(long unidadeId, LocalDate data) {
        return jdbc.update(
                "DELETE FROM excecao_funcionamento WHERE unidade_id = ? AND data = ?",
                unidadeId,
                Date.valueOf(data));
    }

    // ---------------------------------------------------------------- serviços do barbeiro

    public List<ServicoDoBarbeiro> servicosDosBarbeiros(Collection<Long> barbeiroIds) {
        if (barbeiroIds.isEmpty()) {
            return List.of();
        }
        return nomeado.query(
                """
                SELECT bs.barbeiro_id, s.id, s.nome, s.duracao_minutos, bs.preco, s.ativo
                FROM barbeiro_servico bs JOIN servico s ON s.id = bs.servico_id
                WHERE bs.barbeiro_id IN (:ids)
                ORDER BY bs.barbeiro_id, s.nome
                """,
                new MapSqlParameterSource("ids", barbeiroIds),
                (linha, n) ->
                        new ServicoDoBarbeiro(
                                linha.getLong(1),
                                linha.getLong(2),
                                linha.getString(3),
                                linha.getInt(4),
                                linha.getBigDecimal(5),
                                linha.getBoolean(6)));
    }

    public record Preco(long servicoId, BigDecimal preco) {}

    public void substituirServicos(long barbeiroId, List<Preco> precos) {
        jdbc.update("DELETE FROM barbeiro_servico WHERE barbeiro_id = ?", barbeiroId);
        for (Preco preco : precos) {
            jdbc.update(
                    "INSERT INTO barbeiro_servico (barbeiro_id, servico_id, preco) VALUES (?, ?, ?)",
                    barbeiroId,
                    preco.servicoId(),
                    preco.preco());
        }
    }
}
