package com.bladeflow.identidade.aplicacao;

import com.bladeflow.identidade.dominio.Proposito;
import com.bladeflow.identidade.dominio.Telefone;
import com.bladeflow.identidade.dominio.Usuario;
import com.bladeflow.identidade.infra.UsuarioRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * "Esqueci minha senha" (SPEC 3.2, SPEC 7): envia o código só para conta ativa e não anonimizada,
 * mas responde sempre igual e gasta os limites em todo pedido. Também é o primeiro acesso de quem
 * foi cadastrado pela recepção, sem senha.
 */
@Service
public class PedirRecuperacao {

    private final UsuarioRepository usuarios;
    private final EnvioDeSms envio;
    private final TransactionTemplate transacao;

    PedirRecuperacao(UsuarioRepository usuarios, EnvioDeSms envio, TransactionTemplate transacao) {
        this.usuarios = usuarios;
        this.envio = envio;
        this.transacao = transacao;
    }

    public void executar(String telefoneInformado, String ip) {
        String telefone = Telefone.normalizar(telefoneInformado);
        envio.conferirLimites(telefone, ip);
        transacao.executeWithoutResult(status -> {
            Optional<Usuario> conta =
                    usuarios.contaDoTelefone(telefone).filter(Usuario::podeRecuperar);
            conta.ifPresent(usuario ->
                    envio.enviarCodigo(usuario.getId(), telefone, Proposito.RECUPERACAO));
        });
    }
}
