package com.bladeflow.agenda;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/**
 * Porta do pagamento válido de cada agendamento (SPEC 4.5, P39, ADR-0026). Fica no {@code agenda},
 * que mostra a quitação no detalhe e recusa cancelar ou marcar falta em atendimento pago; quem
 * implementa é o {@code pagamento}, que já depende do {@code agenda}. A dependência continua {@code
 * pagamento → agenda}.
 */
public interface PagamentosDaAgenda {

    /** O pagamento não anulado do agendamento; {@code forma} é DINHEIRO, PIX ou CARTAO. */
    record PagamentoValido(
            long id,
            String forma,
            BigDecimal valor,
            BigDecimal gorjeta,
            Instant registradoEm,
            long registradoPor) {}

    /** Os agendamentos sem pagamento válido ficam fora do mapa. */
    Map<Long, PagamentoValido> validos(Collection<Long> agendamentoIds);
}
