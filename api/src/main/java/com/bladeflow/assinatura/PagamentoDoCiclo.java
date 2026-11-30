package com.bladeflow.assinatura;

import java.math.BigDecimal;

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
}
