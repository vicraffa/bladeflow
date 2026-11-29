package com.bladeflow.compartilhado.limites;

import com.bladeflow.compartilhado.erro.ErroDeNegocio;
import java.time.Duration;

/** Limite de tentativas atingido: responde 429 com {@code Retry-After} (ADR-0016). */
public class LimiteExcedidoException extends ErroDeNegocio {

    private final Duration espera;

    public LimiteExcedidoException(String codigo, String mensagem, Duration espera) {
        super(codigo, mensagem);
        this.espera = espera;
    }

    /** Quanto falta para tentar de novo (arredondado para cima, em segundos, na resposta). */
    public Duration getEspera() {
        return espera;
    }
}
