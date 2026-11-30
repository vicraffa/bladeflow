package com.bladeflow.cadastro.aplicacao;

import com.bladeflow.cadastro.infra.ClientesJdbc;
import com.bladeflow.compartilhado.Auditoria;
import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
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

    static final int BUSCA_MINIMA = 3;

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

    /** Por nome (sem acento) ou telefone, a partir de 3 caracteres. */
    @Transactional(readOnly = true)
    public Pagina<ClienteVisto> buscar(String texto, Integer pagina, Integer tamanho) {
        if (texto == null || texto.strip().length() < BUSCA_MINIMA) {
            throw new EntradaInvalidaException(
                    "busca", "Digite pelo menos " + BUSCA_MINIMA + " letras ou números.");
        }
        int[] limites = Pagina.validar(pagina, tamanho);
        Pagina<Contato> contatos = contas.buscar(Perfil.CLIENTE, texto, limites[0], limites[1]);
        Map<Long, Long> clientePorUsuario =
                clientes.porUsuarios(contatos.itens().stream().map(Contato::usuarioId).toList());
        return contatos.map(c ->
                new ClienteVisto(
                        clientePorUsuario.getOrDefault(c.usuarioId(), 0L),
                        c.usuarioId(),
                        c.nome(),
                        c.telefone()));
    }
}
