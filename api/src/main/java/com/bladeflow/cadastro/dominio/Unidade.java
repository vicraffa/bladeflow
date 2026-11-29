package com.bladeflow.cadastro.dominio;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Unidade da barbearia (SPEC 3.1). Ativação e inativação por {@code UPDATE} condicional. */
@Entity
@Table(name = "unidade")
public class Unidade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;
    private String endereco;
    private String telefone;
    private short antecedenciaCancelamentoHoras;
    private boolean ativa;

    protected Unidade() {}

    public static Unidade nova(
            String nome, String endereco, String telefone, int antecedenciaCancelamentoHoras) {
        Unidade unidade = new Unidade();
        unidade.ativa = true;
        unidade.editar(nome, endereco, telefone, antecedenciaCancelamentoHoras);
        return unidade;
    }

    public void editar(
            String nome, String endereco, String telefone, int antecedenciaCancelamentoHoras) {
        this.nome = nome;
        this.endereco = endereco;
        this.telefone = telefone;
        this.antecedenciaCancelamentoHoras = (short) antecedenciaCancelamentoHoras;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEndereco() {
        return endereco;
    }

    public String getTelefone() {
        return telefone;
    }

    public int getAntecedenciaCancelamentoHoras() {
        return antecedenciaCancelamentoHoras;
    }

    public boolean isAtiva() {
        return ativa;
    }
}
