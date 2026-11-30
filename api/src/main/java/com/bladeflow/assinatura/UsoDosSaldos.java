package com.bladeflow.assinatura;

import java.util.Collection;
import java.util.Map;

/**
 * Porta do uso de cada saldo, lido dos agendamentos (SPEC 4.4, P38, ADR-0025). Fica no {@code
 * assinatura}, que mostra os saldos; quem implementa é o {@code agenda}, dono dos itens. A
 * dependência continua {@code agenda → assinatura}.
 */
public interface UsoDosSaldos {

    /**
     * @param reservado itens em agendamento {@code AGENDADO} ou {@code NAO_ATUALIZADO}
     * @param usado itens concluídos, faltas e cancelados sem devolução
     */
    record Uso(int reservado, int usado) {}

    Map<Long, Uso> porSaldo(Collection<Long> saldoIds);
}
