package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.NaoAutenticadoException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dados da própria conta para o painel e o app ({@code GET /v1/me}). */
@Service
public class ConsultarMinhaConta {

    private final UsuarioRepository usuarios;

    ConsultarMinhaConta(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public MinhaConta executar(long usuarioId) {
        Usuario usuario =
                usuarios.findById(usuarioId)
                        .filter(Usuario::podeEntrar)
                        .orElseThrow(() ->
                                new NaoAutenticadoException(
                                        "SESSAO_INVALIDA", "Sua sessão terminou. Entre de novo."));
        return new MinhaConta(
                usuario.getId(), usuario.getNome(), usuario.getTelefone(), usuario.getPerfis());
    }

    public record MinhaConta(long id, String nome, String telefone, Set<Perfil> perfis) {}
}
