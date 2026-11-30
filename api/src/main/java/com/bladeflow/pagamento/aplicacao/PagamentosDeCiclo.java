package com.bladeflow.pagamento.aplicacao;

import com.bladeflow.assinatura.PagamentoDoCiclo;
import com.bladeflow.compartilhado.Auditoria;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final Auditoria auditoria;
    private final Clock relogio;

    PagamentosDeCiclo(JdbcTemplate jdbc, Auditoria auditoria, Clock relogio) {
        this.jdbc = jdbc;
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
}
