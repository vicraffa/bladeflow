package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Telefone;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.ContasDaEquipe;
import com.bladeflow.identidade.infra.CadastroJdbc;
import com.bladeflow.identidade.infra.EquipeJdbc;
import com.bladeflow.identidade.infra.EquipeJdbc.Linha;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tela Equipe (P27, ADR-0030), só ADMIN: criar usuário, marcar ADMIN e ATENDENTE, desativar e
 * reativar. O BARBEIRO nasce e sai no cadastro de barbeiro. Sempre resta um ADMIN ativo, e o ADMIN
 * não tira o próprio acesso. Mudança de perfil ou desativação encerra as sessões da pessoa.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class GestaoDaEquipe {

    /** Perfis que a Equipe marca. */
    public static final Set<Perfil> MARCAVEIS = EnumSet.of(Perfil.ADMIN, Perfil.ATENDENTE);

    private static final int NOME_MAXIMO = 120;

    /** Retrato da auditoria: só perfis e ativação, sem nome nem telefone. */
    record Retrato(List<String> perfis, boolean ativo) {
        static Retrato de(Set<Perfil> perfis, boolean ativo) {
            return new Retrato(perfis.stream().map(Perfil::name).sorted().toList(), ativo);
        }
    }

    private final EquipeJdbc equipe;
    private final ContasDaEquipe contas;
    private final CadastroJdbc cadastro;
    private final UsuarioRepository usuarios;
    private final SairDaConta sessoes;
    private final Auditoria auditoria;

    GestaoDaEquipe(
            EquipeJdbc equipe,
            ContasDaEquipe contas,
            CadastroJdbc cadastro,
            UsuarioRepository usuarios,
            SairDaConta sessoes,
            Auditoria auditoria) {
        this.equipe = equipe;
        this.contas = contas;
        this.cadastro = cadastro;
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<Linha> listar() {
        return equipe.listar();
    }

    @Transactional(readOnly = true)
    public Linha detalhe(long id) {
        return equipe.porId(id).orElseThrow(GestaoDaEquipe::naoEncontrado);
    }

    /**
     * Cria o usuário sem senha (primeiro acesso pela recuperação) ou dá os perfis à conta do
     * telefone que ainda não é da equipe, como um cliente (P33).
     */
    @Transactional
    public long criar(String nome, String telefoneInformado, Set<Perfil> perfis, long quem) {
        String limpo = nome == null ? "" : nome.strip();
        if (limpo.isEmpty() || limpo.length() > NOME_MAXIMO) {
            throw new EntradaInvalidaException("nome", "Informe o nome (até 120 caracteres).");
        }
        if (telefoneInformado == null || telefoneInformado.isBlank()) {
            throw new EntradaInvalidaException("telefone", "Informe o telefone.");
        }
        Set<Perfil> marcados = marcaveis(perfis);
        String telefone = Telefone.normalizar(telefoneInformado);
        cadastro.travarTelefone(telefone);
        usuarios.contaDoTelefone(telefone)
                .flatMap(u -> equipe.porId(u.getId()))
                .ifPresent(u -> {
                    throw new ConflitoException(
                            "JA_NA_EQUIPE", "Este telefone já é de alguém da equipe.");
                });
        long id = 0;
        for (Perfil perfil : marcados) {
            id = contas.garantirPerfil(limpo, telefone, perfil).usuarioId();
        }
        usuarios.flush();
        auditoria.registrar(
                "usuario", id, "EQUIPE_CRIADO", null, Retrato.de(marcados, true), null, quem);
        return id;
    }

    /** Troca ADMIN e ATENDENTE; BARBEIRO e CLIENTE ficam como estão. Igual não faz nada. */
    @Transactional
    public Linha alterarPerfis(long id, Set<Perfil> perfis, long quem) {
        Set<Perfil> desejados = perfis == null ? EnumSet.noneOf(Perfil.class) : perfis;
        if (!MARCAVEIS.containsAll(desejados)) {
            throw new EntradaInvalidaException("perfis", "Só ADMIN e ATENDENTE são marcados aqui.");
        }
        // Trava dos ADMIN antes da linha: a auditoria referencia quem fez, e dois ADMIN agindo um
        // sobre o outro travariam em ordem cruzada (deadlock).
        equipe.travarAdmins();
        if (!equipe.travar(id)) {
            throw naoEncontrado();
        }
        Linha antes = detalhe(id);
        Set<Perfil> atuais = EnumSet.noneOf(Perfil.class);
        antes.perfis().stream().filter(MARCAVEIS::contains).forEach(atuais::add);
        Set<Perfil> novos =
                desejados.isEmpty() ? EnumSet.noneOf(Perfil.class) : EnumSet.copyOf(desejados);
        if (atuais.equals(novos)) {
            return antes;
        }
        if (novos.isEmpty() && !antes.perfis().contains(Perfil.BARBEIRO)) {
            throw new RegraNegocioException(
                    "SEM_PERFIL_DA_EQUIPE",
                    "Marque ao menos um perfil. Para tirar a pessoa da equipe, desative a conta.");
        }
        if (atuais.contains(Perfil.ADMIN) && !novos.contains(Perfil.ADMIN)) {
            if (id == quem) {
                throw new RegraNegocioException(
                        "PROPRIO_ACESSO", "Você não pode tirar o seu próprio perfil de ADMIN.");
            }
            garantirOutroAdmin(antes);
        }
        for (Perfil p : MARCAVEIS) {
            if (novos.contains(p) && !atuais.contains(p)) {
                equipe.adicionarPerfil(id, p);
            } else if (!novos.contains(p) && atuais.contains(p)) {
                equipe.removerPerfil(id, p);
            }
        }
        Linha depois = detalhe(id);
        auditoria.registrar(
                "usuario",
                id,
                "PERFIS_ALTERADOS",
                Retrato.de(antes.perfis(), antes.ativo()),
                Retrato.de(depois.perfis(), depois.ativo()),
                null,
                quem);
        sessoes.encerrarTodas(id);
        return depois;
    }

    /** Desativa e encerra as sessões. Já desativada: devolve como está, sem efeito. */
    @Transactional
    public Linha desativar(long id, long quem) {
        if (id == quem) {
            throw new RegraNegocioException(
                    "PROPRIO_ACESSO", "Você não pode desativar a sua própria conta.");
        }
        equipe.travarAdmins();
        if (!equipe.travar(id)) {
            throw naoEncontrado();
        }
        Linha antes = detalhe(id);
        if (antes.ativo() && antes.perfis().contains(Perfil.ADMIN)) {
            garantirOutroAdmin(antes);
        }
        if (equipe.mudarAtivacao(id, false)) {
            auditoria.registrar(
                    "usuario",
                    id,
                    "EQUIPE_DESATIVADO",
                    Retrato.de(antes.perfis(), true),
                    Retrato.de(antes.perfis(), false),
                    null,
                    quem);
            sessoes.encerrarTodas(id);
        }
        return detalhe(id);
    }

    /** Reativa. Já ativa: devolve como está, sem efeito. */
    @Transactional
    public Linha reativar(long id, long quem) {
        if (!equipe.travar(id)) {
            throw naoEncontrado();
        }
        Linha antes = detalhe(id);
        if (equipe.mudarAtivacao(id, true)) {
            auditoria.registrar(
                    "usuario",
                    id,
                    "EQUIPE_REATIVADO",
                    Retrato.de(antes.perfis(), false),
                    Retrato.de(antes.perfis(), true),
                    null,
                    quem);
        }
        return detalhe(id);
    }

    /** Chame com a trava dos ADMIN já tomada. */
    private void garantirOutroAdmin(Linha alvo) {
        if (alvo.ativo() && equipe.adminsAtivos() <= 1) {
            throw new ConflitoException(
                    "ULTIMO_ADMIN", "A barbearia precisa de ao menos um ADMIN ativo.");
        }
    }

    private static Set<Perfil> marcaveis(Set<Perfil> perfis) {
        if (perfis == null || perfis.isEmpty()) {
            throw new EntradaInvalidaException("perfis", "Marque ao menos um perfil.");
        }
        if (!MARCAVEIS.containsAll(perfis)) {
            throw new EntradaInvalidaException("perfis", "Só ADMIN e ATENDENTE são marcados aqui.");
        }
        return EnumSet.copyOf(perfis);
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Usuário da equipe não encontrado.");
    }
}
