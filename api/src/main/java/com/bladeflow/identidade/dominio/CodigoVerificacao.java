package com.bladeflow.identidade.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Código de 6 dígitos enviado por SMS (P19). Só o HMAC fica no banco; tentativas e uso mudam por
 * {@code UPDATE} condicional no repositório (ADR-0012, ADR-0017).
 */
@Entity
@Table(name = "codigo_verificacao")
public class CodigoVerificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long usuarioId;
    private String telefoneDestino;

    @Enumerated(EnumType.STRING)
    private Proposito proposito;

    private String codigoHash;
    private Instant expiraEm;
    private short tentativas;
    private boolean usado;
    private Instant criadoEm;

    protected CodigoVerificacao() {}

    public static CodigoVerificacao novo(
            long usuarioId,
            String telefoneDestino,
            Proposito proposito,
            String codigoHash,
            Instant agora,
            Instant expiraEm) {
        CodigoVerificacao codigo = new CodigoVerificacao();
        codigo.usuarioId = usuarioId;
        codigo.telefoneDestino = telefoneDestino;
        codigo.proposito = proposito;
        codigo.codigoHash = codigoHash;
        codigo.criadoEm = agora;
        codigo.expiraEm = expiraEm;
        return codigo;
    }

    public Long getId() {
        return id;
    }

    public String getCodigoHash() {
        return codigoHash;
    }
}
