package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.erro.NaoAutenticadoException;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Login por telefone e senha (SPEC 3, P18). Toda falha responde igual, sem dizer se o telefone
 * existe; a senha é conferida mesmo sem usuário, para o tempo de resposta não denunciar.
 *
 * <p>Os limites de tentativa (P31) vêm antes do Argon2, e a verificação da senha roda fora de
 * transação: não segura conexão do banco enquanto espera a vez no teto de verificações.
 */
@Service
public class EntrarNaConta {

    private static final Logger log = LoggerFactory.getLogger(EntrarNaConta.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final EmissaoDeSessao emissao;
    private final LimitesDeLogin limites;
    private final Clock relogio;
    private final String hashFicticio;

    EntrarNaConta(
            UsuarioRepository usuarios,
            PasswordEncoder senhas,
            EmissaoDeSessao emissao,
            LimitesDeLogin limites,
            Clock relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.emissao = emissao;
        this.limites = limites;
        this.relogio = relogio;
        this.hashFicticio = senhas.encode("senha-ficticia-para-tempo-constante");
    }

    /**
     * @param ip endereço de origem da requisição (já resolvido pelo proxy confiável), só para o
     *     limite por IP; nunca é gravado em claro
     */
    public Sessao executar(String telefoneInformado, String senha, Canal canal, String ip) {
        limites.conferirIp(ip);
        String telefone = Telefone.normalizar(telefoneInformado);
        limites.conferirTelefone(telefone);

        Optional<Usuario> encontrado = usuarios.findByTelefoneAndTelefoneVerificadoTrue(telefone);
        String hash =
                encontrado.map(Usuario::getSenhaHash).filter(h -> h != null).orElse(hashFicticio);
        boolean senhaConfere = limites.noTetoDeArgon2(() -> senhas.matches(senha, hash));
        if (encontrado.isEmpty() || !encontrado.get().podeEntrar() || !senhaConfere) {
            limites.registrarFalha(telefone);
            throw credenciaisInvalidas();
        }

        Usuario usuario = encontrado.get();
        Instant agora = Instant.now(relogio);
        Sessao sessao =
                emissao.emitir(
                        usuario,
                        canal,
                        UUID.randomUUID(),
                        EmissaoDeSessao.fimDaSessaoNova(canal, agora),
                        agora);
        log.info("login usuario={} canal={}", usuario.getId(), canal);
        return sessao;
    }

    private static NaoAutenticadoException credenciaisInvalidas() {
        return new NaoAutenticadoException(
                "CREDENCIAIS_INVALIDAS", "Telefone ou senha incorretos.");
    }
}
