package com.bladeflow.pagamento.aplicacao;

import com.bladeflow.assinatura.PagamentoDoCiclo;
import com.bladeflow.compartilhado.Auditoria;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pagamento do ciclo de assinatura, na transação da contratação ou da renovação (SPEC 4.4, 4.5,
 * P29, ADR-0024). Um pagamento válido por ciclo (índice único parcial). Correção e anulação entram
 * no PR de pagamentos.
 */
@Component
class PagamentosDeCiclo implements PagamentoDoCiclo {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;
    private final Auditoria auditoria;
    private final Clock relogio;

    PagamentosDeCiclo(
            JdbcTemplate jdbc,
            NamedParameterJdbcTemplate nomeado,
            Auditoria auditoria,
            Clock relogio) {
        this.jdbc = jdbc;
        this.nomeado = nomeado;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public long registrar(long cicloId, long unidadeId, BigDecimal valor, Forma forma, long quem) {
        long id =
                jdbc.queryForObject(
                        """
                        INSERT INTO pagamento (unidade_id, ciclo_assinatura_id, valor, forma,
                                               registrado_por, registrado_em)
                        VALUES (?, ?, ?, ?, ?, ?) RETURNING id
                        """,
                        Long.class,
                        unidadeId,
                        cicloId,
                        valor,
                        forma.name(),
                        quem,
                        Timestamp.from(Instant.now(relogio)));
        Map<String, Object> depois = new LinkedHashMap<>();
        depois.put("cicloId", cicloId);
        depois.put("unidadeId", unidadeId);
        depois.put("valor", valor.toPlainString());
        depois.put("forma", forma.name());
        auditoria.registrar("pagamento", id, "PAGAMENTO_REGISTRADO", null, depois, null, quem);
        return id;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, PagamentoDoCicloVisto> validos(Collection<Long> cicloIds) {
        Map<Long, PagamentoDoCicloVisto> mapa = new HashMap<>();
        if (cicloIds.isEmpty()) {
            return mapa;
        }
        nomeado.query(
                """
                SELECT ciclo_assinatura_id, id, forma, valor, gorjeta, registrado_em
                FROM pagamento
                WHERE ciclo_assinatura_id IN (:ciclos) AND anulado_em IS NULL
                """,
                new MapSqlParameterSource("ciclos", cicloIds),
                linha -> {
                    mapa.put(
                            linha.getLong(1),
                            new PagamentoDoCicloVisto(
                                    linha.getLong(2),
                                    Forma.valueOf(linha.getString(3)),
                                    linha.getBigDecimal(4),
                                    linha.getBigDecimal(5),
                                    linha.getTimestamp(6).toInstant()));
                });
        return mapa;
    }
}
