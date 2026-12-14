package com.bladeflow.identidade.dominio;

import com.bladeflow.compartilhado.seguranca.Perfil;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** Conta de acesso: equipe ou cliente (SPEC 5). Os perfis são N:N ({@code usuario_perfil}). */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;
    private String telefone;
    private String senhaHash;
    private boolean telefoneVerificado;
    private boolean ativo;
    private Instant criadoEm;
    private Instant anonimizadoEm;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_perfil", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "perfil")
    @Enumerated(EnumType.STRING)
    private Set<Perfil> perfis = new HashSet<>();

    protected Usuario() {}

    /** Usuário da equipe com senha já definida e telefone confirmado (ex.: primeiro ADMIN). */
    public static Usuario equipe(
            String nome, String telefone, String senhaHash, Set<Perfil> perfis, Instant agora) {
        Usuario usuario = new Usuario();
        usuario.nome = nome;
        usuario.telefone = telefone;
        usuario.senhaHash = senhaHash;
        usuario.telefoneVerificado = true;
        usuario.ativo = true;
        usuario.criadoEm = agora;
        usuario.perfis = new HashSet<>(perfis);
        return usuario;
    }

    /**
     * Usuário da equipe criado pelo painel, sem senha (P27): o primeiro acesso é pela recuperação
     * de senha, que confirma o telefone.
     */
    public static Usuario equipeSemSenha(
            String nome, String telefone, Perfil perfil, Instant agora) {
        Usuario usuario = new Usuario();
        usuario.nome = nome;
        usuario.telefone = telefone;
        usuario.telefoneVerificado = false;
        usuario.ativo = true;
        usuario.criadoEm = agora;
        usuario.perfis = new HashSet<>(Set.of(perfil));
        return usuario;
    }

    /** Dá o perfil à conta; ter de novo não muda nada. Retorna se o perfil foi acrescentado. */
    public boolean adicionarPerfil(Perfil perfil) {
        return perfis.add(perfil);
    }

    /** Cadastro pelo app, ainda sem o código SMS confirmado: não entra e expira em 1 hora. */
    public static Usuario cadastroPendente(
            String nome, String telefone, String senhaHash, Instant agora) {
        Usuario usuario = new Usuario();
        usuario.nome = nome;
        usuario.telefone = telefone;
        usuario.senhaHash = senhaHash;
        usuario.telefoneVerificado = false;
        usuario.ativo = true;
        usuario.criadoEm = agora;
        return usuario;
    }

    /** Novo pedido de cadastro do mesmo telefone: vale o nome e a senha mais recentes. */
    public void refazerCadastroPendente(String nome, String senhaHash, Instant agora) {
        this.nome = nome;
        this.senhaHash = senhaHash;
        this.criadoEm = agora;
    }

    /** Nome corrigido pela recepção na ficha do cliente. */
    public void renomear(String nome) {
        this.nome = nome;
    }

    /** Código de cadastro confirmado: o telefone é do usuário, que passa a ser cliente. */
    public void confirmarCadastro() {
        this.telefoneVerificado = true;
        this.perfis.add(Perfil.CLIENTE);
    }

    /**
     * Senha nova pelo código de recuperação. Confirma o telefone: é assim que o cliente cadastrado
     * pela recepção ganha acesso ao app.
     */
    public void redefinirSenha(String senhaHash) {
        this.senhaHash = senhaHash;
        this.telefoneVerificado = true;
    }

    /** Senha nova escolhida por quem já está logado (P40); o telefone já está confirmado. */
    public void trocarSenha(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    /** Pode receber código de recuperação: conta ativa e não anonimizada. */
    public boolean podeRecuperar() {
        return ativo && anonimizadoEm == null;
    }

    /** Só entra quem está ativo, não anonimizado, com telefone confirmado e senha definida. */
    public boolean podeEntrar() {
        return ativo && anonimizadoEm == null && telefoneVerificado && senhaHash != null;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getTelefone() {
        return telefone;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Set<Perfil> getPerfis() {
        return perfis.isEmpty() ? EnumSet.noneOf(Perfil.class) : EnumSet.copyOf(perfis);
    }
}
