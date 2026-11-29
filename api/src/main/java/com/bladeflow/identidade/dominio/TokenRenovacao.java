package com.bladeflow.identidade.dominio;

import com.bladeflow.compartilhado.seguranca.Canal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Token de renovação: só o SHA-256 fica no banco. Rotação a cada uso; a família liga os tokens de
 * uma mesma sessão (ADR-0013). O uso é marcado por {@code UPDATE} condicional no repository.
 */
@Entity
@Table(name = "token_renovacao")
public class TokenRenovacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long usuarioId;
    private UUID familiaId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    private Canal canal;

    private Instant expiraEm;
    private Instant criadoEm;
    private Instant usadoEm;
    private Instant revogadoEm;

    protected TokenRenovacao() {}

    public static TokenRenovacao novo(
            long usuarioId,
            UUID familiaId,
            String tokenHash,
            Canal canal,
            Instant agora,
            Instant expiraEm) {
        TokenRenovacao token = new TokenRenovacao();
        token.usuarioId = usuarioId;
        token.familiaId = familiaId;
        token.tokenHash = tokenHash;
        token.canal = canal;
        token.criadoEm = agora;
        token.expiraEm = expiraEm;
        return token;
    }

    public boolean valido(Instant agora) {
        return revogadoEm == null && expiraEm.isAfter(agora);
    }

    /** Usado há no máximo {@code janela}: tolerância para renovações em paralelo. */
    public boolean usadoDentroDe(Duration janela, Instant agora) {
        return usadoEm != null && !usadoEm.plus(janela).isBefore(agora);
    }

    public long getUsuarioId() {
        return usuarioId;
    }

    public UUID getFamiliaId() {
        return familiaId;
    }

    public Canal getCanal() {
        return canal;
    }

    public Instant getExpiraEm() {
        return expiraEm;
    }
}
