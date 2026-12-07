package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.compartilhado.Fuso;
import com.bladeflow.compartilhado.Pagina;
import com.bladeflow.compartilhado.erro.EntradaInvalidaException;
import com.bladeflow.compartilhado.erro.NaoEncontradoException;
import com.bladeflow.compartilhado.seguranca.Perfil;
import com.bladeflow.compartilhado.seguranca.UsuarioAutenticado;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leituras da agenda com autorização por objeto (CLAUDE.md): a recepção vê tudo; o barbeiro só a
 * própria agenda, sem o telefone do cliente (P02); o cliente só os próprios, e o de outro é 404.
 */
@Service
@Transactional(readOnly = true)
public class ConsultasDaAgenda {

    static final int PERIODO_MAXIMO_DIAS = 31;

    public enum Periodo {
        PROXIMOS,
        HISTORICO
    }

    private final AgendamentoRepository agendamentos;
    private final CatalogoDaAgenda catalogo;
    private final VistaDoAgendamento vista;
    private final Clock relogio;

    ConsultasDaAgenda(
            AgendamentoRepository agendamentos,
            CatalogoDaAgenda catalogo,
            VistaDoAgendamento vista,
            Clock relogio) {
        this.agendamentos = agendamentos;
        this.catalogo = catalogo;
        this.vista = vista;
        this.relogio = relogio;
    }

    /** O recém-criado, para a resposta do POST (quem criou acabou de passar pela autorização). */
    public AgendamentoVisto criado(long id, UsuarioAutenticado usuario) {
        Agendamento agendamento =
                agendamentos.findById(id).orElseThrow(ConsultasDaAgenda::naoEncontrado);
        return vista.montar(List.of(agendamento), recepcao(usuario)).getFirst();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE', 'BARBEIRO')")
    public AgendamentoVisto detalhe(long id, UsuarioAutenticado usuario) {
        Agendamento agendamento =
                agendamentos.findById(id).orElseThrow(ConsultasDaAgenda::naoEncontrado);
        if (!recepcao(usuario)) {
            Optional<Long> barbeiro = catalogo.barbeiroDoUsuario(usuario.usuarioId());
            if (barbeiro.isEmpty() || !barbeiro.get().equals(agendamento.getBarbeiroId())) {
                throw naoEncontrado();
            }
        }
        return vista.montar(List.of(agendamento), recepcao(usuario)).getFirst();
    }

    /** Agenda dos dias {@code de..ate} (inclusive, São Paulo), até 31 dias. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE', 'BARBEIRO')")
    public List<AgendamentoVisto> agenda(
            LocalDate de,
            LocalDate ate,
            Long unidadeId,
            Long barbeiroId,
            UsuarioAutenticado usuario) {
        if (de == null || ate == null) {
            throw new EntradaInvalidaException("inicio", "Informe o início e o fim do período.");
        }
        if (ate.isBefore(de) || ate.isAfter(de.plusDays(PERIODO_MAXIMO_DIAS - 1))) {
            throw new EntradaInvalidaException(
                    "fim", "Informe um período de até " + PERIODO_MAXIMO_DIAS + " dias.");
        }
        Long filtroBarbeiro = barbeiroId;
        if (!recepcao(usuario)) {
            Optional<Long> proprio = catalogo.barbeiroDoUsuario(usuario.usuarioId());
            if (proprio.isEmpty()) {
                return List.of();
            }
            filtroBarbeiro = proprio.get();
        }
        List<Agendamento> lista =
                agendamentos.doPeriodo(
                        de.atStartOfDay(Fuso.SAO_PAULO).toInstant(),
                        ate.plusDays(1).atStartOfDay(Fuso.SAO_PAULO).toInstant(),
                        unidadeId,
                        filtroBarbeiro);
        return vista.montar(lista, recepcao(usuario));
    }

    @PreAuthorize("hasRole('CLIENTE')")
    public Pagina<AgendamentoVisto> meus(
            UsuarioAutenticado usuario, Periodo periodo, Integer pagina, Integer tamanho) {
        int[] limites = Pagina.validar(pagina, tamanho);
        Optional<Long> cliente = catalogo.clienteDoUsuario(usuario.usuarioId());
        if (cliente.isEmpty()) {
            return new Pagina<>(List.of(), limites[0], limites[1], 0);
        }
        PageRequest pedido = PageRequest.of(limites[0], limites[1]);
        Instant agora = Instant.now(relogio);
        Page<Agendamento> resultado =
                periodo == Periodo.HISTORICO
                        ? agendamentos.historicoDoCliente(cliente.get(), agora, pedido)
                        : agendamentos.proximosDoCliente(cliente.get(), agora, pedido);
        return new Pagina<>(
                vista.montar(resultado.getContent(), false),
                limites[0],
                limites[1],
                resultado.getTotalElements());
    }

    /** Histórico do cliente na ficha da recepção (todos, do mais recente ao mais antigo). */
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Pagina<AgendamentoVisto> doCliente(long clienteId, Integer pagina, Integer tamanho) {
        int[] limites = Pagina.validar(pagina, tamanho);
        if (catalogo.clientes(List.of(clienteId)).isEmpty()) {
            throw new NaoEncontradoException("Cliente não encontrado.");
        }
        Page<Agendamento> resultado =
                agendamentos.todosDoCliente(clienteId, PageRequest.of(limites[0], limites[1]));
        return new Pagina<>(
                vista.montar(resultado.getContent(), true),
                limites[0],
                limites[1],
                resultado.getTotalElements());
    }

    /** O do próprio cliente; o de outro cliente responde 404, sem dizer que existe. */
    @PreAuthorize("hasRole('CLIENTE')")
    public AgendamentoVisto meu(long id, UsuarioAutenticado usuario) {
        Optional<Long> cliente = catalogo.clienteDoUsuario(usuario.usuarioId());
        Agendamento agendamento =
                agendamentos
                        .findById(id)
                        .filter(a -> cliente.isPresent() && cliente.get() == a.getClienteId())
                        .orElseThrow(ConsultasDaAgenda::naoEncontrado);
        return vista.montar(List.of(agendamento), false).getFirst();
    }

    private static boolean recepcao(UsuarioAutenticado usuario) {
        return usuario.tem(Perfil.ADMIN) || usuario.tem(Perfil.ATENDENTE);
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Agendamento não encontrado.");
    }
}
