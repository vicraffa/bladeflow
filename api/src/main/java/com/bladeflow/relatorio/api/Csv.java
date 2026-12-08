package com.bladeflow.relatorio.api;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * CSV dos relatórios (ADR-0028): UTF-8 com BOM, separador {@code ;}, vírgula decimal e datas
 * dd/MM/aaaa, para abrir direto no Excel em português. Aspas quando o texto pede.
 */
final class Csv {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String BOM = "﻿";

    private final StringBuilder texto = new StringBuilder(BOM);

    Csv linha(Object... celulas) {
        for (int i = 0; i < celulas.length; i++) {
            if (i > 0) {
                texto.append(';');
            }
            texto.append(celula(celulas[i]));
        }
        texto.append("\r\n");
        return this;
    }

    static String celula(Object valor) {
        if (valor == null) {
            return "";
        }
        String s =
                switch (valor) {
                    case BigDecimal b -> b.setScale(2).toPlainString().replace('.', ',');
                    case LocalDate d -> DATA.format(d);
                    default -> valor.toString();
                };
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }

    ResponseEntity<byte[]> resposta(String nome) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nome).build().toString())
                .body(texto.toString().getBytes(StandardCharsets.UTF_8));
    }

    /** Valor da API (ponto decimal) com vírgula, como o Excel em português espera. */
    static String dinheiro(String valor) {
        return valor.replace('.', ',');
    }

    static String forma(String forma) {
        return switch (forma) {
            case "DINHEIRO" -> "Dinheiro";
            case "PIX" -> "Pix";
            case "CARTAO" -> "Cartão";
            default -> forma;
        };
    }
}
