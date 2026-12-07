package com.bladeflow.relatorio.aplicacao;

import com.bladeflow.assinatura.AssinaturasDosClientes;
import com.bladeflow.assinatura.AssinaturasDosClientes.AssinaturaDoCliente;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.relatorio.infra.ClientesVistosJdbc;
import com.bladeflow.relatorio.infra.ClientesVistosJdbc.Linha;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Clientes vistos pela recepção (painel-v1, rodada 3; ADR-0027): busca com o resumo da assinatura e
 * dos atendimentos, e a ficha. Só ADMIN e ATENDENTE; o cliente usa as rotas {@code /v1/me}.
 */
@Service
@Transactional(readOnly = true)
@PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
public class ClientesDaRecepcaoVistos {

    static final int BUSCA_MINIMA = 3;

    public enum FiltroDeAssinatura {
        COM,
        SEM,
        EXPIRADA
    }

    public record ClienteDaRecepcao(
            long id,
            long usuarioId,
            String nome,
            String telefone,
            boolean acessoAoApp,
            AssinaturaDoCliente assinatura,
            Instant ultimoAtendimento,
            Instant proximoAgendamento) {}

    public record FichaDoCliente(
            long id,
            long usuarioId,
            String nome,
            String telefone,
            boolean acessoAoApp,
            String observacoes,
            AssinaturaDoCliente assinatura,
            Instant ultimoAtendimento,
            Instant proximoAgendamento) {}

    private final ClientesVistosJdbc clientes;
    private final AssinaturasDosClientes assinaturas;
    private final Clock relogio;

    ClientesDaRecepcaoVistos(
            ClientesVistosJdbc clientes, AssinaturasDosClientes assinaturas, Clock relogio) {
        this.clientes = clientes;
        this.assinaturas = assinaturas;
        this.relogio = relogio;
    }

    /** Busca vazia lista todos; com texto, a partir de 3 letras ou números (P34). */
    public Pagina<ClienteDaRecepcao> buscar(
            String busca, FiltroDeAssinatura filtro, Integer pagina, Integer tamanho) {
        String limpo = busca == null ? "" : busca.strip();
        if (!limpo.isEmpty() && limpo.length() < BUSCA_MINIMA) {
            throw new EntradaInvalidaException(
                    "busca", "Digite pelo menos " + BUSCA_MINIMA + " letras ou números.");
        }
        int[] limites = Pagina.validar(pagina, tamanho);
        String texto = limpo.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String digitos = limpo.replaceAll("\\D", "");
        String assinatura = filtro == null ? "" : filtro.name();
        Instant agora = relogio.instant();
        LocalDate hoje = LocalDate.ofInstant(agora, Fuso.SAO_PAULO);
        List<Linha> linhas =
                clientes.buscar(texto, digitos, assinatura, hoje, agora, limites[0], limites[1]);
        Map<Long, AssinaturaDoCliente> porCliente =
                assinaturas.porCliente(linhas.stream().map(Linha::clienteId).toList());
        return new Pagina<>(
                linhas.stream()
                        .map(l ->
                                new ClienteDaRecepcao(
                                        l.clienteId(),
                                        l.usuarioId(),
                                        l.nome(),
                                        l.telefone(),
                                        l.acessoAoApp(),
                                        porCliente.get(l.clienteId()),
                                        l.ultimoAtendimento(),
                                        l.proximoAgendamento()))
                        .toList(),
                limites[0],
                limites[1],
                clientes.contar(texto, digitos, assinatura, hoje, agora));
    }

    public FichaDoCliente ficha(long clienteId) {
        Linha l =
                clientes.ficha(clienteId, relogio.instant())
                        .orElseThrow(() -> new NaoEncontradoException("Cliente não encontrado."));
        return new FichaDoCliente(
                l.clienteId(),
                l.usuarioId(),
                l.nome(),
                l.telefone(),
                l.acessoAoApp(),
                l.observacoes(),
                assinaturas.porCliente(List.of(clienteId)).get(clienteId),
                l.ultimoAtendimento(),
                l.proximoAgendamento());
    }
}
