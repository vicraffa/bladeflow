package com.bladeflow.identidade.dominio;

import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import java.util.regex.Pattern;

/** Telefone em E.164, só Brasil (+55, P19). Aceita entrada com ou sem máscara. */
public final class Telefone {

    private static final Pattern E164_BRASIL = Pattern.compile("^\\+55[1-9][0-9]{9,10}$");

    private Telefone() {}

    /**
     * Normaliza para E.164: {@code (11) 98765-4321}, {@code 11987654321} e {@code +5511987654321}
     * viram {@code +5511987654321}.
     *
     * @throws EntradaInvalidaException se não for um telefone brasileiro válido
     */
    public static String normalizar(String bruto) {
        if (bruto == null || bruto.isBlank()) {
            throw invalido();
        }
        String texto = bruto.strip();
        String digitos = texto.replaceAll("\\D", "");
        if (!texto.startsWith("+")) {
            digitos = digitos.replaceFirst("^0+", "");
            if (digitos.length() == 10 || digitos.length() == 11) {
                digitos = "55" + digitos;
            }
        }
        String e164 = "+" + digitos;
        if (!E164_BRASIL.matcher(e164).matches()) {
            throw invalido();
        }
        return e164;
    }

    private static EntradaInvalidaException invalido() {
        return new EntradaInvalidaException(
                "telefone", "Informe um telefone do Brasil com DDD, ex.: (11) 98765-4321.");
    }
}
