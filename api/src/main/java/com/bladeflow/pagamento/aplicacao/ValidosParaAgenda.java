package com.bladeflow.pagamento.aplicacao;

import com.bladeflow.agenda.PagamentosDaAgenda;
import com.bladeflow.pagamento.infra.PagamentosJdbc;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Implementa a porta do {@code agenda}: o pagamento válido de cada agendamento (ADR-0026). */
@Component
class ValidosParaAgenda implements PagamentosDaAgenda {

    private final PagamentosJdbc pagamentos;

    ValidosParaAgenda(PagamentosJdbc pagamentos) {
        this.pagamentos = pagamentos;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, PagamentoValido> validos(Collection<Long> agendamentoIds) {
        return pagamentos.validosDosAgendamentos(agendamentoIds).stream()
                .collect(
                        Collectors.toMap(
                                PagamentosJdbc.Pagamento::agendamentoId,
                                p ->
                                        new PagamentoValido(
                                                p.id(),
                                                p.forma().name(),
                                                p.valor(),
                                                p.gorjeta(),
                                                p.registradoEm(),
                                                p.registradoPor())));
    }
}
