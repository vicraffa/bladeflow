package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.infra.ClientesJdbc;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.identidade.ContasDaEquipe;
import com.bladeflow.identidade.ContasDaEquipe.Contato;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Clientes pela recepção (P13, SPEC 3.2): cadastro rápido com nome e telefone, sem senha, e busca
 * para escolher o cliente de um agendamento. O primeiro acesso ao app é pela recuperação de senha.
 */
@Service
@PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
public class ClientesDaRecepcao {

    public record ClienteVisto(long id, long usuarioId, String nome, String telefone) {}

    public record ClienteCadastrado(ClienteVisto cliente, boolean contaExistente) {}

    private final ContasDaEquipe contas;
    private final ClientesJdbc clientes;
    private final Auditoria auditoria;

    ClientesDaRecepcao(ContasDaEquipe contas, ClientesJdbc clientes, Auditoria auditoria) {
        this.contas = contas;
        this.clientes = clientes;
        this.auditoria = auditoria;
    }

    /**
     * Telefone com conta reaproveita a conta, que ganha o perfil CLIENTE (como o barbeiro, P33).
     */
    @Transactional
    public ClienteCadastrado cadastrar(String nome, String telefone, long quem) {
        ContasDaEquipe.Conta conta =
                contas.garantirPerfil(
                        GestaoDeUnidades.texto("nome", nome, 120), telefone, Perfil.CLIENTE);
        ClientesJdbc.Garantido cliente = clientes.garantir(conta.usuarioId());
        if (cliente.criado()) {
            auditoria.registrar(
                    "cliente",
                    cliente.clienteId(),
                    "CLIENTE_CADASTRADO_PELA_RECEPCAO",
                    null,
                    Map.of(
                            "usuarioId",
                            conta.usuarioId(),
                            "contaExistente",
                            conta.contaExistente()),
                    null,
                    quem);
        }
        Contato contato = contas.contatos(List.of(conta.usuarioId())).get(conta.usuarioId());
        return new ClienteCadastrado(
                new ClienteVisto(
                        cliente.clienteId(), conta.usuarioId(), contato.nome(), contato.telefone()),
                conta.contaExistente());
    }

    static final int OBSERVACOES_MAXIMO = 500;

    /**
     * Corrige o nome e as observações (campo nulo fica como está; observações em branco apagam). O
     * telefone é o login e não muda por aqui. Observações ficam fora de logs e da auditoria.
     */
    @Transactional
    public void editar(long clienteId, String nome, String observacoes) {
        long usuarioId =
                clientes.usuarios(List.of(clienteId)).entrySet().stream()
                        .findFirst()
                        .map(Map.Entry::getValue)
                        .orElseThrow(() -> new NaoEncontradoException("Cliente não encontrado."));
        if (nome != null) {
            contas.renomear(usuarioId, GestaoDeUnidades.texto("nome", nome, 120));
        }
        if (observacoes != null) {
            String limpo = observacoes.strip();
            if (limpo.length() > OBSERVACOES_MAXIMO) {
                throw new EntradaInvalidaException(
                        "observacoes", "Escreva até " + OBSERVACOES_MAXIMO + " caracteres.");
            }
            clientes.atualizarObservacoes(clienteId, limpo.isEmpty() ? null : limpo);
        }
    }
}
