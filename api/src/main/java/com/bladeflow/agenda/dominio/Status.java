package com.bladeflow.agenda.dominio;

/** Estados do agendamento (SPEC 4.2). Só {@code AGENDADO} ocupa horário. */
public enum Status {
    AGENDADO,
    CONCLUIDO,
    CANCELADO,
    NAO_COMPARECEU,
    NAO_ATUALIZADO
}
