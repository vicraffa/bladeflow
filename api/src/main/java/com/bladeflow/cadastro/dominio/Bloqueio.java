package com.bladeflow.cadastro.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Período em que o barbeiro não atende (SPEC 3.1), em instantes UTC. */
@Entity
@Table(name = "bloqueio")
public class Bloqueio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long barbeiroId;
    private Instant inicio;
    private Instant fim;
    private String motivo;
    private Long criadoPor;
    private Instant criadoEm;

    protected Bloqueio() {}

    public static Bloqueio novo(
            long barbeiroId,
            Instant inicio,
            Instant fim,
            String motivo,
            long criadoPor,
            Instant agora) {
        Bloqueio bloqueio = new Bloqueio();
        bloqueio.barbeiroId = barbeiroId;
        bloqueio.inicio = inicio;
        bloqueio.fim = fim;
        bloqueio.motivo = motivo;
        bloqueio.criadoPor = criadoPor;
        bloqueio.criadoEm = agora;
        return bloqueio;
    }

    public boolean encerrado(Instant agora) {
        return !fim.isAfter(agora);
    }

    public Long getId() {
        return id;
    }

    public long getBarbeiroId() {
        return barbeiroId;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public String getMotivo() {
        return motivo;
    }
}
