package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.PagamentosDaAgenda;
import com.bladeflow.agenda.PagamentosDaAgenda.PagamentoValido;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.dominio.AgendamentoItem;
import com.bladeflow.agenda.dominio.MotivoCancelamento;
import com.bladeflow.agenda.dominio.Origem;
import com.bladeflow.agenda.dominio.Status;
import com.bladeflow.cadastro.CatalogoDaAgenda;
import com.bladeflow.cadastro.CatalogoDaAgenda.ClienteDaAgenda;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Monta a visão dos agendamentos com nomes, buscando unidades, barbeiros e clientes de uma vez. */
@Component
public class VistaDoAgendamento {

    public record ItemVisto(
            long servicoId, String nome, BigDecimal preco, int duracaoMinutos, boolean coberto) {}

    /**
     * @param clienteTelefone só para ATENDENTE e ADMIN; nulo para barbeiro e cliente (P02)
     * @param pagamento o pagamento não anulado; só para ATENDENTE e ADMIN, nulo para barbeiro e
     *     cliente (como o telefone)
     * @param quitado tem pagamento válido ou não deve nada (SPEC 4.5)
     */
    public record AgendamentoVisto(
            long id,
            long unidadeId,
            String unidadeNome,
            Long barbeiroId,
            String barbeiroNome,
            long clienteId,
            String clienteNome,
            String clienteTelefone,
            Instant inicio,
            Instant fim,
            Status status,
            boolean semPreferencia,
            boolean encaixe,
            Origem origem,
            List<ItemVisto> itens,
            BigDecimal total,
            BigDecimal valorDevido,
            BigDecimal desconto,
            PagamentoValido pagamento,
            boolean quitado,
            MotivoCancelamento motivoCancelamento,
            Origem origemCancelamento,
            Instant canceladoEm) {}

    private final CatalogoDaAgenda catalogo;
    private final PagamentosDaAgenda pagamentos;

    VistaDoAgendamento(CatalogoDaAgenda catalogo, PagamentosDaAgenda pagamentos) {
        this.catalogo = catalogo;
        this.pagamentos = pagamentos;
    }

    public List<AgendamentoVisto> montar(List<Agendamento> agendamentos, boolean daRecepcao) {
        if (agendamentos.isEmpty()) {
            return List.of();
        }
        Set<Long> unidadeIds = new HashSet<>();
        Set<Long> barbeiroIds = new HashSet<>();
        Set<Long> clienteIds = new HashSet<>();
        Set<Long> servicoIds = new HashSet<>();
        for (Agendamento a : agendamentos) {
            unidadeIds.add(a.getUnidadeId());
            if (a.getBarbeiroId() != null) {
                barbeiroIds.add(a.getBarbeiroId());
            }
            clienteIds.add(a.getClienteId());
            a.getItens().forEach(i -> servicoIds.add(i.getServicoId()));
        }
        Map<Long, String> unidades = catalogo.nomesDasUnidades(unidadeIds);
        Map<Long, String> barbeiros = catalogo.nomesDosBarbeiros(barbeiroIds);
        Map<Long, ClienteDaAgenda> clientes = catalogo.clientes(clienteIds);
        Map<Long, String> servicos = catalogo.nomesDosServicos(servicoIds);
        Map<Long, PagamentoValido> validos =
                pagamentos.validos(agendamentos.stream().map(Agendamento::getId).toList());
        return agendamentos.stream()
                .map(a -> {
                    ClienteDaAgenda cliente = clientes.get(a.getClienteId());
                    PagamentoValido pagamento = validos.get(a.getId());
                    return new AgendamentoVisto(
                            a.getId(),
                            a.getUnidadeId(),
                            unidades.getOrDefault(a.getUnidadeId(), ""),
                            a.getBarbeiroId(),
                            a.getBarbeiroId() == null
                                    ? null
                                    : barbeiros.getOrDefault(a.getBarbeiroId(), ""),
                            a.getClienteId(),
                            cliente == null ? "" : cliente.nome(),
                            daRecepcao && cliente != null ? cliente.telefone() : null,
                            a.getInicio(),
                            a.getFim(),
                            a.getStatus(),
                            a.isSemPreferencia(),
                            a.isEncaixe(),
                            a.getOrigem(),
                            a.getItens().stream()
                                    .map((AgendamentoItem i) ->
                                            new ItemVisto(
                                                    i.getServicoId(),
                                                    Objects.requireNonNullElse(
                                                            servicos.get(i.getServicoId()), ""),
                                                    i.getPrecoSnapshot(),
                                                    i.getDuracaoSnapshot(),
                                                    i.isCoberto()))
                                    .toList(),
                            a.total(),
                            a.valorDevido(),
                            a.getDesconto(),
                            daRecepcao ? pagamento : null,
                            pagamento != null || a.valorDevido().signum() == 0,
                            a.getMotivoCancelamento(),
                            a.getOrigemCancelamento(),
                            a.getCanceladoEm());
                })
                .toList();
    }
}
