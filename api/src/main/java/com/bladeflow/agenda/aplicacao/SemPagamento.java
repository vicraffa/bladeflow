package com.bladeflow.agenda.aplicacao;

import com.bladeflow.agenda.aplicacao.VistaDoAgendamento.AgendamentoVisto;
import com.bladeflow.agenda.dominio.Agendamento;
import com.bladeflow.agenda.infra.AgendamentoRepository;
import com.bladeflow.compartilhado.Dinheiro;
import com.bladeflow.compartilhado.Pagina;
import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pendência "sem pagamento" da recepção, paginada, com o total a receber de toda a pendência (SPEC
 * 4.5, P39).
 */
@Service
public class SemPagamento {

    /** {@code aReceber} soma todas as páginas. */
    public record Pendencias(BigDecimal aReceber, Pagina<AgendamentoVisto> agendamentos) {}

    private final AgendamentoRepository agendamentos;
    private final VistaDoAgendamento vista;

    SemPagamento(AgendamentoRepository agendamentos, VistaDoAgendamento vista) {
        this.agendamentos = agendamentos;
        this.vista = vista;
    }

    /** {@code unidadeId} nulo = todas as unidades. */
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ADMIN', 'ATENDENTE')")
    public Pendencias pendencias(Long unidadeId, Integer pagina, Integer tamanho) {
        int[] limites = Pagina.validar(pagina, tamanho);
        Page<Agendamento> resultado =
                agendamentos.semPagamento(unidadeId, PageRequest.of(limites[0], limites[1]));
        return new Pendencias(
                Dinheiro.normalizar(agendamentos.aReceber(unidadeId)),
                new Pagina<>(
                        vista.montar(resultado.getContent(), true),
                        limites[0],
                        limites[1],
                        resultado.getTotalElements()));
    }
}
