package com.bladeflow.cadastro.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Serviço do catálogo (SPEC 3.1). A duração é múltiplo de 15 minutos; mudá-la não altera
 * agendamentos existentes, que guardam a própria duração (SPEC 4.1).
 */
@Entity
@Table(name = "servico")
public class Servico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;
    private short duracaoMinutos;
    private BigDecimal precoReferencia;
    private boolean ativo;

    protected Servico() {}

    public static Servico novo(String nome, int duracaoMinutos, BigDecimal precoReferencia) {
        Servico servico = new Servico();
        servico.ativo = true;
        servico.editar(nome, duracaoMinutos, precoReferencia);
        return servico;
    }

    public void editar(String nome, int duracaoMinutos, BigDecimal precoReferencia) {
        this.nome = nome;
        this.duracaoMinutos = (short) duracaoMinutos;
        this.precoReferencia = precoReferencia;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public int getDuracaoMinutos() {
        return duracaoMinutos;
    }

    public BigDecimal getPrecoReferencia() {
        return precoReferencia;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
