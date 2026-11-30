# P38 — Crédito da assinatura na agenda

**Status:** Decidido (30/11/2026) · **Bloqueia o banco:** Não (as colunas já existem desde a V2)

## Contexto
O segundo PR das assinaturas liga o crédito à reserva, ao cancelamento e às faltas (SPEC 4.2 a 4.4, P01, P35, P37). Alguns detalhes não estavam fixados.

## Decisão
1. **Cobertura por serviço**, na data do início em São Paulo: assinatura ATIVA com um ciclo que cubra a data (inclusive o futuro já pago e com cancelamento agendado). Serviço do plano com quantidade → coberto e consome 1; ilimitado → coberto sem consumir; fora do plano → avulso. Sem ciclo que cubra a data → tudo avulso.
2. **Sem crédito ou no limite, recusa** (P37): 409 `SALDO_INSUFICIENTE` ou `LIMITE_AGENDAMENTOS_FUTUROS`.
3. **Avulso só pela recepção:** o painel manda `avulso: true` e o agendamento não usa a assinatura. Pelo app → 422 `AVULSO_SO_NO_PAINEL`.
4. **O limite de agendamentos futuros conta só os que usam a assinatura** (`AGENDADO`, ainda não terminados, com pelo menos um item coberto). Avulsos não contam.
5. **Devolução:** quando o cancelamento devolve (barbearia; cliente dentro do prazo; ADMIN "devolver mesmo assim"), cada item coberto volta uma vez, marcado em `credito_devolvido_em`. Falta e concluído consomem; `NAO_ATUALIZADO` segue reservado até a correção.
6. **Leituras:**
   - agendamento: `coberto` por item e `valorDevido` (avulsos − desconto); `total` continua a soma dos preços gravados;
   - saldo: `reservado` (itens em `AGENDADO` ou `NAO_ATUALIZADO`), `usado` (concluídos, faltas, cancelados sem devolução) e `disponivel` (nulo = ilimitado);
   - disponibilidade: `cobertura` por serviço e `limiteAtingido`, para o cliente do app e, no painel, com `clienteId`.

Refletido na SPEC 4.4 e 6.1 (v1.26), no ADR-0025 e em `docs/padroes/api.md`. Fecha o passo 4 da SPEC 11.
