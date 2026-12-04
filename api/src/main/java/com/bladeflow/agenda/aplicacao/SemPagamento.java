package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.compartilhado.Dinheiro;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Pendência "sem pagamento" da recepção, com o total a receber (SPEC 4.5, P39). */
@Service
public class SemPagamento {

    public record Pendencias(BigDecimal aReceber, List<AgendamentoVisto> agendamentos) {}

    private final AgendamentoRepository agendamentos;
    private final VistaDoAgendamento vista;

    SemPagamento(AgendamentoRepository agendamentos, VistaDoAgendamento vista) {
        this.agendamentos = agendamentos;
        this.vista = vista;
    }

    /** {@code unidadeId} nulo = todas as unidades. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Pendencias pendencias(Long unidadeId) {
        List<AgendamentoVisto> vistos = vista.montar(agendamentos.semPagamento(unidadeId), true);
        BigDecimal total =
                vistos.stream()
                        .map(AgendamentoVisto::valorDevido)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Pendencias(Dinheiro.normalizar(total), vistos);
    }
}
