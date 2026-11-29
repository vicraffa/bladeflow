package com.bladeflow.identidade.aplicacao;

import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o primeiro ADMIN na subida (ADR-0015), com os perfis ADMIN e ATENDENTE. Só age quando não há
 * nenhum ADMIN; variáveis incompletas impedem a API de subir.
 */
@Component
@EnableConfigurationProperties(PropriedadesAdminInicial.class)
public class CriarAdminInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CriarAdminInicial.class);

    private final PropriedadesAdminInicial propriedades;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final Auditoria auditoria;
    private final Clock relogio;

    CriarAdminInicial(
            PropriedadesAdminInicial propriedades,
            UsuarioRepository usuarios,
            PasswordEncoder senhas,
            Auditoria auditoria,
            Clock relogio) {
        this.propriedades = propriedades;
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.auditoria = auditoria;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        if (usuarios.existeComPerfil(Perfil.ADMIN)) {
            return;
        }
        if (propriedades.nenhumaDefinida()) {
            log.warn(
                    "nenhum ADMIN cadastrado; defina BLADEFLOW_ADMIN_INICIAL_NOME, _TELEFONE e"
                            + " _SENHA para criar o primeiro");
            return;
        }
        List<String> problemas = propriedades.problemas();
        if (!problemas.isEmpty()) {
            throw new IllegalStateException(
                    "Primeiro ADMIN não criado: " + String.join("; ", problemas));
        }
        String telefone = Telefone.normalizar(propriedades.telefone());
        if (usuarios.existsByTelefone(telefone)) {
            throw new IllegalStateException(
                    "Primeiro ADMIN não criado: BLADEFLOW_ADMIN_INICIAL_TELEFONE já pertence a"
                            + " outra conta");
        }
        Usuario admin =
                usuarios.save(
                        Usuario.equipe(
                                propriedades.nome().strip(),
                                telefone,
                                senhas.encode(propriedades.senha()),
                                EnumSet.of(Perfil.ADMIN, Perfil.ATENDENTE),
                                Instant.now(relogio)));
        auditoria.registrar(
                "usuario",
                admin.getId(),
                "ADMIN_INICIAL_CRIADO",
                null,
                Map.of("perfis", List.of("ADMIN", "ATENDENTE")),
                null,
                null);
        log.info("admin inicial criado id={}", admin.getId());
    }
}
