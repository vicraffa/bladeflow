package com.bladeflow.compartilhado.erro;

import java.util.Map;

/**
 * Regra de negócio violada: responde 422 (ex.: {@code ANTECEDENCIA_INSUFICIENTE}). As {@code
 * propriedades} vão como campos extras do Problem Details (ex.: os avisos do encaixe), sem dado
 * pessoal.
 */
public class RegraNegocioException extends ErroDeNegocio {

    private final Map<String, Object> propriedades;

    public RegraNegocioException(String codigo, String mensagem) {
        this(codigo, mensagem, Map.of());
    }

    public RegraNegocioException(String codigo, String mensagem, Map<String, Object> propriedades) {
        super(codigo, mensagem);
        this.propriedades = Map.copyOf(propriedades);
    }

    public Map<String, Object> getPropriedades() {
        return propriedades;
    }
}
