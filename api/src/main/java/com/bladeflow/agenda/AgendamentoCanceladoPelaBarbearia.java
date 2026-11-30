package com.bladeflow.agenda;

/**
 * Evento publicado na transação do cancelamento pela barbearia (SPEC 4.3, ADR-0007, ADR-0022). Só
 * ids, sem dado pessoal. O módulo de notificações avisa o cliente quando existir.
 */
public record AgendamentoCanceladoPelaBarbearia(long agendamentoId, long clienteId) {}
