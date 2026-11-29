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
import org.springframework.transaction.annotation.Transactional;

/**
 * Login por telefone e senha (SPEC 3, P18). Toda falha responde igual, sem dizer se o telefone
 * existe; a senha é conferida mesmo sem usuário, para o tempo de resposta não denunciar.
 */
@Service
public class EntrarNaConta {

    private static final Logger log = LoggerFactory.getLogger(EntrarNaConta.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final EmissaoDeSessao emissao;
    private final Clock relogio;
    private final String hashFicticio;

    EntrarNaConta(
            UsuarioRepository usuarios,
            PasswordEncoder senhas,
            EmissaoDeSessao emissao,
            Clock relogio) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.emissao = emissao;
        this.relogio = relogio;
        this.hashFicticio = senhas.encode("senha-ficticia-para-tempo-constante");
    }

    @Transactional
    public Sessao executar(String telefoneInformado, String senha, Canal canal) {
        String telefone = Telefone.normalizar(telefoneInformado);
        Optional<Usuario> encontrado = usuarios.findByTelefoneAndTelefoneVerificadoTrue(telefone);
        String hash =
                encontrado.map(Usuario::getSenhaHash).filter(h -> h != null).orElse(hashFicticio);
        boolean senhaConfere = senhas.matches(senha, hash);
        if (encontrado.isEmpty() || !encontrado.get().podeEntrar() || !senhaConfere) {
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
