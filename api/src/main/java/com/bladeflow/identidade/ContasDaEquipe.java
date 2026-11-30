package com.bladeflow.identidade;

import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.Telefone;
import com.bladeflow.compartilhado.erro.ConflitoException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.BuscaDeContas;
import com.bladeflow.identidade.infra.CadastroJdbc;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * API pública do módulo para outros módulos (ADR-0018, ADR-0021): contas por telefone (barbeiro e
 * cliente da recepção), contatos e busca. Usada pelo cadastro de barbeiro (P27, P33), pelos
 * clientes da recepção e pela agenda; depois pela tela Equipe.
 */
@Service
public class ContasDaEquipe {

    /**
     * @param contaExistente {@code true} quando o telefone já tinha conta e ela ganhou o perfil
     */
    public record Conta(long usuarioId, boolean contaExistente) {}

    /** Nome e telefone para mostrar à equipe; o telefone é nulo em conta anonimizada. */
    public record Contato(long usuarioId, String nome, String telefone) {}

    private final UsuarioRepository usuarios;
    private final CadastroJdbc cadastro;
    private final BuscaDeContas busca;
    private final Clock relogio;

    ContasDaEquipe(
            UsuarioRepository usuarios, CadastroJdbc cadastro, BuscaDeContas busca, Clock relogio) {
        this.usuarios = usuarios;
        this.cadastro = cadastro;
        this.busca = busca;
        this.relogio = relogio;
    }

    /**
     * Garante uma conta com o perfil para o telefone (P33). Conta ativa do telefone ganha o perfil
     * e mantém o nome; sem conta, cria uma sem senha, com primeiro acesso pela recuperação.
     *
     * @throws ConflitoException {@code CONTA_DESATIVADA} se a conta do telefone está desativada
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Conta garantirPerfil(String nome, String telefoneInformado, Perfil perfil) {
        String telefone = Telefone.normalizar(telefoneInformado);
        // Mesma trava do cadastro pelo app: quem cria conta para o telefone espera a vez, até o
        // fim da transação (regressão da revisão do PR #7).
        cadastro.travarTelefone(telefone);
        Optional<Usuario> existente = usuarios.contaDoTelefone(telefone);
        if (existente.isPresent()) {
            Usuario usuario = existente.get();
            if (!usuario.podeRecuperar()) {
                throw new ConflitoException(
                        "CONTA_DESATIVADA",
                        "Este telefone é de uma conta desativada. Reative a conta na Equipe.");
            }
            usuario.adicionarPerfil(perfil);
            return new Conta(usuario.getId(), true);
        }
        Usuario novo =
                usuarios.save(
                        Usuario.equipeSemSenha(
                                nome.strip(), telefone, perfil, Instant.now(relogio)));
        return new Conta(novo.getId(), false);
    }

    /** Nome e telefone por id do usuário (ex.: clientes da agenda para a recepção). */
    @Transactional(readOnly = true)
    public Map<Long, Contato> contatos(Collection<Long> usuarioIds) {
        Map<Long, Contato> contatos = new HashMap<>();
        busca.porIds(usuarioIds)
                .forEach(l ->
                        contatos.put(
                                l.usuarioId(), new Contato(l.usuarioId(), l.nome(), l.telefone())));
        return contatos;
    }

    /**
     * Contas com o perfil cujo nome contém o texto (sem diferenciar maiúsculas nem acentos) ou cujo
     * telefone contém os dígitos informados. Só contas não anonimizadas, em ordem de nome.
     */
    @Transactional(readOnly = true)
    public Pagina<Contato> buscar(Perfil perfil, String texto, int pagina, int tamanho) {
        String limpo = texto.strip();
        String semCuringas = limpo.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String digitos = limpo.replaceAll("\\D", "");
        List<Contato> itens =
                busca.buscar(perfil.name(), semCuringas, digitos, pagina, tamanho).stream()
                        .map(l -> new Contato(l.usuarioId(), l.nome(), l.telefone()))
                        .toList();
        return new Pagina<>(
                itens, pagina, tamanho, busca.contar(perfil.name(), semCuringas, digitos));
    }

    /** Nomes para mostrar (ex.: barbeiros na lista do app), por id do usuário. */
    @Transactional(readOnly = true)
    public Map<Long, String> nomes(Collection<Long> usuarioIds) {
        Map<Long, String> nomes = new HashMap<>();
        usuarios.findAllById(usuarioIds).forEach(u -> nomes.put(u.getId(), u.getNome()));
        return nomes;
    }
}
