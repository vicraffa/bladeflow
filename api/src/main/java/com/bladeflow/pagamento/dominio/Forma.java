package com.bladeflow.pagamento.dominio;

/** Forma única do pagamento presencial (SPEC 4.5): não existe pagamento dividido. */
public enum Forma {
    DINHEIRO,
    PIX,
    CARTAO
}
