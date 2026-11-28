# P12 — Mudanças de cadastro com agenda futura

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
O admin cria um bloqueio, altera jornada, inativa barbeiro ou muda duração de serviço sobre horários já marcados.

## Opções
- (a) Impedir a alteração enquanto houver agendamentos no período.
- (b) Mostrar os conflitos e permitir cancelar em lote, com notificação e devolução de crédito (cancelamento pela barbearia).

## Proposta
(b). Mudança de duração de serviço não altera agendamentos já existentes.

## Decisão
Mesmo comportamento da realocação (P14). Ao criar bloqueio, alterar jornada ou inativar barbeiro com agendamentos ativos no período:
1. O painel mostra os agendamentos afetados antes de salvar; o admin confirma ciente.
2. Cada afetado é redistribuído para outro barbeiro da mesma unidade, pela regra do "qualquer um" (P04), mantendo o preço gravado e o crédito reservado; o cliente é notificado.
3. O que não couber fica sem barbeiro e entra na lista de pendências, para a recepção atribuir ou cancelar (cancelamento pela barbearia).
Mudança de duração de serviço não altera agendamentos existentes (vale a `duracao_snapshot`).
