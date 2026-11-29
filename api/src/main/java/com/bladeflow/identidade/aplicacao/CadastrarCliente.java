package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.RegraNegocioException;
import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.CadastroJdbc;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cadastro pelo app (SPEC 3.2, P32): cria a conta sem o telefone confirmado e envia o código. A
 * resposta é sempre a mesma; se o número já tem conta, o SMS orienta a recuperar a senha.
 *
 * <p>Ordem: termos, limites de envio, hash da senha (fora de transação, no teto de Argon2) e só
 * então a transação, travada pelo telefone.
 */
@Service
public class CadastrarCliente {

    private final UsuarioRepository usuarios;
    private final CadastroJdbc cadastro;
    private final EnvioDeSms envio;
    private final LimitesDeLogin limites;
    private final PasswordEncoder senhas;
    private final PropriedadesTermos termos;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    CadastrarCliente(
            UsuarioRepository usuarios,
            CadastroJdbc cadastro,
            EnvioDeSms envio,
            LimitesDeLogin limites,
            PasswordEncoder senhas,
            PropriedadesTermos termos,
            TransactionTemplate transacao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.cadastro = cadastro;
        this.envio = envio;
        this.limites = limites;
        this.senhas = senhas;
        this.termos = termos;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    public void executar(
            String nome, String telefoneInformado, String senha, String versaoTermos, String ip) {
        if (!termos.versao().equals(versaoTermos)) {
            throw new RegraNegocioException(
                    "TERMOS_DESATUALIZADOS",
                    "Os termos de uso mudaram. Leia e aceite a versão atual para continuar.");
        }
        String telefone = Telefone.normalizar(telefoneInformado);
        envio.conferirLimites(telefone, ip);
        String hash = limites.noTetoDeArgon2(() -> senhas.encode(senha));

        transacao.executeWithoutResult(status -> {
            cadastro.travarTelefone(telefone);
            if (usuarios.contaDoTelefone(telefone).isPresent()) {
                envio.enviarOrientacaoDeContaExistente(telefone);
                return;
            }
            Instant agora = Instant.now(relogio);
            Usuario usuario =
                    usuarios.findFirstByTelefoneAndTelefoneVerificadoFalseAndSenhaHashNotNullOrderByCriadoEmDesc(
                                    telefone)
                            .map(pendente -> {
                                pendente.refazerCadastroPendente(nome.strip(), hash, agora);
                                return pendente;
                            })
                            .orElseGet(() ->
                                    usuarios.save(
                                            Usuario.cadastroPendente(
                                                    nome.strip(), telefone, hash, agora)));
            cadastro.registrarAceite(usuario.getId(), termos.versao(), agora);
            envio.enviarCodigo(usuario.getId(), telefone, Proposito.CADASTRO);
        });
    }
}
