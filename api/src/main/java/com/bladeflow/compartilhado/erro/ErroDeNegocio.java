package com.bladeflow.compartilhado.erro;

/**
 * Base dos erros de negócio. O {@code codigo} é estável, em maiúsculas, e é o que o front usa para
 * escolher a mensagem (catálogo em docs/padroes/api.md).
 */
public abstract class ErroDeNegocio extends RuntimeException {

    private final String codigo;

    protected ErroDeNegocio(String codigo, String mensagem) {
        super(mensagem);
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
