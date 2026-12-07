package com.bladeflow.assinatura;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/**
 * Porta do pagamento do ciclo (SPEC 4.4, P29, ADR-0024). A contratação e a renovação gravam o
 * pagamento na mesma transação; quem implementa é o módulo {@code pagamento}, que já depende do
 * {@code assinatura}. Sem pagamento, o ciclo não é criado.
 */
public interface PagamentoDoCiclo {

    enum Forma {
        DINHEIRO,
        PIX,
        CARTAO
    }

    /**
     * @return o id do pagamento
     */
    long registrar(long cicloId, long unidadeId, BigDecimal valor, Forma forma, long quem);

    /** Pagamento válido de um ciclo: a ficha mostra e o ADMIN corrige (forma e gorjeta, P39). */
    record PagamentoDoCicloVisto(
            long id, Forma forma, BigDecimal valor, BigDecimal gorjeta, Instant registradoEm) {}

    /** Pagamentos válidos (não anulados) por id do ciclo; ciclo sem pagamento válido fica fora. */
    Map<Long, PagamentoDoCicloVisto> validos(Collection<Long> cicloIds);
}
