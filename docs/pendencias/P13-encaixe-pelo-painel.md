# P13 — Regras de encaixe pelo painel

**Status:** Decidido (28/11/2026), segue a proposta · **Bloqueia o banco:** Não

## Contexto
Decidido: o painel terá encaixe (cliente sem horário marcado). Falta definir quais regras ele pode ignorar.

## Proposta
| Regra | Proposta |
|---|---|
| Antecedência de 1h | Pode ignorar |
| Fora da jornada | Pode, com confirmação |
| Horário bloqueado | Pode, com confirmação |
| Sobreposição com outro cliente | Nunca |

## Perguntas
1. Confirma a tabela?
2. Encaixe aceita cliente não identificado (sem cadastro)?

## Decisão
1. Tabela confirmada como proposta. Fora da jornada e horário bloqueado exigem confirmação de quem cria; a confirmação fica registrada em `auditoria`. Sobreposição nunca, nem com outro agendamento do barbeiro nem da mesma conta.
2. **Não.** Todo encaixe tem cliente cadastrado. Para quem não tem conta, a recepção faz um cadastro rápido (nome e telefone, sem senha). `agendamento.cliente_id` continua obrigatório.

Refletido na SPEC 3.1 e 4.1.
