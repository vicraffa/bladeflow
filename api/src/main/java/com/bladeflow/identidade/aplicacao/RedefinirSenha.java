package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Senha nova pelo código de recuperação (SPEC 3.2): confirma o telefone, encerra todas as outras
 * sessões, audita e entra no canal pedido (app ou painel).
 */
@Service
public class RedefinirSenha {

    private static final Logger log = LoggerFactory.getLogger(RedefinirSenha.class);

    private final UsuarioRepository usuarios;
    private final CodigosDeVerificacao codigos;
    private final LimitesDeLogin limites;
    private final LimitesDeConfirmacao limitesDeConfirmacao;
    private final PasswordEncoder senhas;
    private final SairDaConta sair;
    private final EmissaoDeSessao emissao;
    private final Auditoria auditoria;
    private final Clock relogio;

    RedefinirSenha(
            UsuarioRepository usuarios,
            CodigosDeVerificacao codigos,
            LimitesDeLogin limites,
            LimitesDeConfirmacao limitesDeConfirmacao,
            PasswordEncoder senhas,
            SairDaConta sair,
            EmissaoDeSessao emissao,
            Auditoria auditoria,
            Clock relogio) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.limites = limites;
        this.limitesDeConfirmacao = limitesDeConfirmacao;
        this.senhas = senhas;
        this.sair = sair;
        this.emissao = emissao;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    /** A tentativa gasta fica gravada mesmo quando o código é recusado. */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public Sessao executar(
            String telefoneInformado, String codigo, String novaSenha, Canal canal, String ip) {
        String telefone = Telefone.normalizar(telefoneInformado);
        limitesDeConfirmacao.conferir(ip, telefone);
        Optional<Usuario> conta = usuarios.contaDoTelefone(telefone).filter(Usuario::podeRecuperar);
        boolean confere =
                conta.isPresent()
                        ? codigos.conferir(conta.get().getId(), Proposito.RECUPERACAO, codigo)
                        : codigos.recusarSemCodigo(codigo);
        if (!confere) {
            limitesDeConfirmacao.registrarFalha(telefone);
            throw ConfirmarCadastro.codigoInvalido();
        }
        Usuario usuario = conta.get();
        usuario.redefinirSenha(limites.noTetoDeArgon2(() -> senhas.encode(novaSenha)));
        sair.encerrarTodas(usuario.getId());
        auditoria.registrar(
                "usuario",
                usuario.getId(),
                "SENHA_REDEFINIDA",
                null,
                Map.of("canal", canal.name()),
                null,
                usuario.getId());

        Instant agora = Instant.now(relogio);
        Sessao sessao =
                emissao.emitir(
                        usuario,
                        canal,
                        UUID.randomUUID(),
                        EmissaoDeSessao.fimDaSessaoNova(canal, agora),
                        agora);
        log.info("senha redefinida usuario={} canal={}", usuario.getId(), canal);
        return sessao;
    }
}
