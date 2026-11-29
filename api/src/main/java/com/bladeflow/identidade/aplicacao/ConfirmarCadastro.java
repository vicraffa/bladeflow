package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.CadastroJdbc;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirma o cadastro pelo código SMS (SPEC 3.2): o telefone fica verificado, o usuário vira
 * CLIENTE e já sai com a sessão do app. Toda falha responde igual ({@code CODIGO_INVALIDO}) e passa
 * pelos limites de confirmação, com ou sem cadastro pendente (ADR-0017).
 */
@Service
public class ConfirmarCadastro {

    private static final Logger log = LoggerFactory.getLogger(ConfirmarCadastro.class);

    private final UsuarioRepository usuarios;
    private final CadastroJdbc cadastro;
    private final CodigosDeVerificacao codigos;
    private final EmissaoDeSessao emissao;
    private final LimitesDeConfirmacao limites;
    private final Clock relogio;

    ConfirmarCadastro(
            UsuarioRepository usuarios,
            CadastroJdbc cadastro,
            CodigosDeVerificacao codigos,
            EmissaoDeSessao emissao,
            LimitesDeConfirmacao limites,
            Clock relogio) {
        this.usuarios = usuarios;
        this.cadastro = cadastro;
        this.codigos = codigos;
        this.emissao = emissao;
        this.limites = limites;
        this.relogio = relogio;
    }

    /** A tentativa gasta fica gravada mesmo quando o código é recusado. */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public Sessao executar(String telefoneInformado, String codigo, String ip) {
        String telefone = Telefone.normalizar(telefoneInformado);
        limites.conferir(ip, telefone);
        cadastro.travarTelefone(telefone);
        Optional<Usuario> pendente =
                usuarios.contaDoTelefone(telefone).isPresent()
                        ? Optional.empty()
                        : usuarios
                                .findFirstByTelefoneAndTelefoneVerificadoFalseAndSenhaHashNotNullOrderByCriadoEmDesc(
                                        telefone);
        boolean confere =
                pendente.isPresent()
                        ? codigos.conferir(pendente.get().getId(), Proposito.CADASTRO, codigo)
                        : codigos.recusarSemCodigo(codigo);
        if (!confere) {
            limites.registrarFalha(telefone);
            throw codigoInvalido();
        }
        Usuario usuario = pendente.get();
        usuario.confirmarCadastro();
        usuarios.flush();
        cadastro.criarCliente(usuario.getId());

        Instant agora = Instant.now(relogio);
        Sessao sessao =
                emissao.emitir(
                        usuario,
                        Canal.APP,
                        UUID.randomUUID(),
                        EmissaoDeSessao.fimDaSessaoNova(Canal.APP, agora),
                        agora);
        log.info("cadastro confirmado usuario={}", usuario.getId());
        return sessao;
    }

    static RegraNegocioException codigoInvalido() {
        return new RegraNegocioException(
                "CODIGO_INVALIDO", "Código inválido ou vencido. Peça um novo código.");
    }
}
