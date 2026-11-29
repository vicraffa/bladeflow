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
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirma o cadastro pelo código SMS (SPEC 3.2): o telefone fica verificado, o usuário vira
 * CLIENTE e já sai com a sessão do app. Toda falha responde igual ({@code CODIGO_INVALIDO}).
 */
@Service
public class ConfirmarCadastro {

    private static final Logger log = LoggerFactory.getLogger(ConfirmarCadastro.class);

    private final UsuarioRepository usuarios;
    private final CadastroJdbc cadastro;
    private final CodigosDeVerificacao codigos;
    private final EmissaoDeSessao emissao;
    private final Clock relogio;

    ConfirmarCadastro(
            UsuarioRepository usuarios,
            CadastroJdbc cadastro,
            CodigosDeVerificacao codigos,
            EmissaoDeSessao emissao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.cadastro = cadastro;
        this.codigos = codigos;
        this.emissao = emissao;
        this.relogio = relogio;
    }

    /** A tentativa gasta fica gravada mesmo quando o código é recusado. */
    @Transactional(noRollbackFor = RegraNegocioException.class)
    public Sessao executar(String telefoneInformado, String codigo) {
        String telefone = Telefone.normalizar(telefoneInformado);
        cadastro.travarTelefone(telefone);
        if (usuarios.contaDoTelefone(telefone).isPresent()) {
            throw codigoInvalido();
        }
        Usuario usuario =
                usuarios.findFirstByTelefoneAndTelefoneVerificadoFalseAndSenhaHashNotNullOrderByCriadoEmDesc(
                                telefone)
                        .orElseThrow(ConfirmarCadastro::codigoInvalido);
        if (!codigos.conferir(usuario.getId(), Proposito.CADASTRO, codigo)) {
            throw codigoInvalido();
        }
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
