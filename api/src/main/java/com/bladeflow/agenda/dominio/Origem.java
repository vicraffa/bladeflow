package com.bladeflow.agenda.dominio;

/** De onde veio o agendamento: sempre o canal do token, nunca o corpo da requisição. */
public enum Origem {
    APP,
    PAINEL
}
