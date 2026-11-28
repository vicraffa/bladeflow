# P01 — Status NAO_ATUALIZADO

**Status:** Decidido (28/11/2026), segue a proposta · **Bloqueia o banco:** Sim

## Contexto
Decidido: agendamento sem alteração de status 1 hora depois de passar vai para `NAO_ATUALIZADO`.

## Perguntas
1. O crédito de assinatura continua reservado até alguém corrigir o status?
2. A 1 hora conta a partir do início ou do fim do horário?
3. O agendamento aparece na lista de pendências?
4. Para quais status a equipe pode corrigir depois (CONCLUIDO, NAO_COMPARECEU, CANCELADO)?
5. O que o cliente vê no app enquanto o agendamento está em NAO_ATUALIZADO?

## Proposta
1. Sim, continua reservado. 2. Do fim. 3. Sim. 4. Qualquer um dos três, com auditoria. 5. "Aguardando confirmação da barbearia", sem mostrar como usado nem devolvido.

## Decisão
Todas as propostas aceitas:
1. O crédito continua reservado até a correção.
2. A 1 hora conta do fim do horário.
3. Aparece na lista de pendências.
4. Pode ser corrigido para `CONCLUIDO`, `NAO_COMPARECEU` ou `CANCELADO`, com auditoria.
5. No app: "Aguardando confirmação da barbearia", sem o crédito aparecer como usado nem como devolvido.

Refletido na SPEC 4.2.
