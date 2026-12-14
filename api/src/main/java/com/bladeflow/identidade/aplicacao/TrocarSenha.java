package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.NaoAutenticadoException;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca de senha de quem está logado (SPEC 3.2, P40): confere a senha atual, grava a nova, encerra
 * as outras sessões (a atual continua) e audita. A conta fica travada durante a troca, então duas
 * trocas ao mesmo tempo se enfileiram e a segunda já confere contra a senha nova. Repetir o pedido
 * depois de uma troca certa é recusado como senha atual incorreta, sem efeito.
 */
@Service
public class TrocarSenha {

    static final String SENHA_ATUAL_INCORRETA = "SENHA_ATUAL_INCORRETA";

    private static final Logger log = LoggerFactory.getLogger(TrocarSenha.class);

    private final UsuarioRepository usuarios;
    private final LimitesDeLogin limites;
    private final PasswordEncoder senhas;
    private final SairDaConta sair;
    private final Auditoria auditoria;

    TrocarSenha(
            UsuarioRepository usuarios,
            LimitesDeLogin limites,
            PasswordEncoder senhas,
            SairDaConta sair,
            Auditoria auditoria) {
        this.usuarios = usuarios;
        this.limites = limites;
        this.senhas = senhas;
        this.sair = sair;
        this.auditoria = auditoria;
    }

    /** A falha fica contada mesmo quando a senha atual é recusada. */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public void executar(UsuarioAutenticado quem, String senhaAtual, String novaSenha) {
        long id = quem.usuarioId();
        Usuario usuario =
                usuarios.travar(id)
                        .filter(Usuario::podeEntrar)
                        .orElseThrow(() ->
                                new NaoAutenticadoException(
                                        "SESSAO_INVALIDA", "Sua sessão terminou. Entre de novo."));
        // Só depois da trava: pedidos na fila veem as falhas de quem passou antes (revisão do #34).
        limites.conferirTrocaDeSenha(id);

        String hashAtual = usuario.getSenhaHash();
        if (!limites.noTetoDeArgon2(() -> senhas.matches(senhaAtual, hashAtual))) {
            limites.registrarFalhaNaTrocaDeSenha(id);
            throw new RegraNegocioException(SENHA_ATUAL_INCORRETA, "A senha atual não confere.");
        }

        usuario.trocarSenha(limites.noTetoDeArgon2(() -> senhas.encode(novaSenha)));
        sair.encerrarOutras(id, quem.sessaoId());
        auditoria.registrar(
                "usuario",
                id,
                "SENHA_TROCADA",
                null,
                Map.of("canal", quem.canal().name()),
                null,
                id);
        log.info("senha trocada usuario={} canal={}", id, quem.canal());
    }
}
