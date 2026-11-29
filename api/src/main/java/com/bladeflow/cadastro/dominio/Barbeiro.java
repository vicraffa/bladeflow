package com.bladeflow.cadastro.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Barbeiro, alocado em uma unidade por vez (P14). O nome e o telefone são da conta ({@code
 * usuario}); aqui fica só o vínculo.
 */
@Entity
@Table(name = "barbeiro")
public class Barbeiro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long usuarioId;
    private Long unidadeId;
    private boolean ativo;

    protected Barbeiro() {}

    public static Barbeiro novo(long usuarioId, long unidadeId) {
        Barbeiro barbeiro = new Barbeiro();
        barbeiro.usuarioId = usuarioId;
        barbeiro.unidadeId = unidadeId;
        barbeiro.ativo = true;
        return barbeiro;
    }

    /** Muda a unidade na hora (P14); retorna se mudou. */
    public boolean realocar(long novaUnidadeId) {
        if (unidadeId == novaUnidadeId) {
            return false;
        }
        unidadeId = novaUnidadeId;
        return true;
    }

    public Long getId() {
        return id;
    }

    public long getUsuarioId() {
        return usuarioId;
    }

    public long getUnidadeId() {
        return unidadeId;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
