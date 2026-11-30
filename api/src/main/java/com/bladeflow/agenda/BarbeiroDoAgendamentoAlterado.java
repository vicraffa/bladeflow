package com.bladeflow.agenda;

/**
 * Evento publicado quando o agendamento troca de barbeiro (redistribuição ou atribuição; SPEC 4.1,
 * P14, ADR-0023). Só ids, sem dado pessoal. O módulo de notificações avisa o cliente.
 */
public record BarbeiroDoAgendamentoAlterado(long agendamentoId, long clienteId) {}
