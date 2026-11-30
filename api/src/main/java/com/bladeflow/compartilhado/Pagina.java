package com.bladeflow.compartilhado;

import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import java.util.List;
import java.util.function.Function;

/** Lista paginada no formato da API: {@code { itens, pagina, tamanho, total }} (padroes/api.md). */
public record Pagina<T>(List<T> itens, int pagina, int tamanho, long total) {

    public static final int TAMANHO_PADRAO = 20;
    public static final int TAMANHO_MAXIMO = 100;

    public <R> Pagina<R> map(Function<T, R> conversor) {
        return new Pagina<>(itens.stream().map(conversor).toList(), pagina, tamanho, total);
    }

    /** Confere {@code pagina >= 0} e {@code 1 <= tamanho <= 100}; nulos viram o padrão. */
    public static int[] validar(Integer pagina, Integer tamanho) {
        int p = pagina == null ? 0 : pagina;
        int t = tamanho == null ? TAMANHO_PADRAO : tamanho;
        if (p < 0) {
            throw new EntradaInvalidaException("pagina", "A página começa em 0.");
        }
        if (t < 1 || t > TAMANHO_MAXIMO) {
            throw new EntradaInvalidaException(
                    "tamanho", "O tamanho vai de 1 a " + TAMANHO_MAXIMO + ".");
        }
        return new int[] {p, t};
    }
}
