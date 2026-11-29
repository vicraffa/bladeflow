/**
 * Núcleo comum: auditoria, relógio, fuso, dinheiro, erros e segurança de requisição.
 *
 * <p>Módulo aberto: todos os módulos dependem dele, inclusive dos subpacotes ({@code erro}). Não
 * contém regra de negócio de nenhum módulo.
 */
@ApplicationModule(displayName = "Compartilhado", type = ApplicationModule.Type.OPEN)
package com.bladeflow.compartilhado;

import org.springframework.modulith.ApplicationModule;
