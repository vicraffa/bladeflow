package com.bladeflow.compartilhado.seguranca;

/** Perfis de acesso (N:N por usuário). Viram autoridades {@code ROLE_<perfil>}. */
public enum Perfil {
    ADMIN,
    ATENDENTE,
    BARBEIRO,
    CLIENTE
}
