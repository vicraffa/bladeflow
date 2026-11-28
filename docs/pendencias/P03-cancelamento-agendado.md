# P03 — Estado "cancelamento agendado" da assinatura

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não mais

## Contexto
Decidido: cancelamento vale no fim do ciclo, sem reembolso, mantendo agendamentos que já reservaram crédito.

## Perguntas
1. Criar um status `CANCELAMENTO_AGENDADO` (assinatura ativa até o fim, sem renovação)?
2. O cliente pode continuar agendando com a assinatura até o fim do ciclo?
3. O admin pode desfazer o cancelamento antes do fim?

## Proposta
1. Sim. 2. Sim. 3. Sim, com auditoria. No fim do ciclo o job passa para `CANCELADA`.

## Decisão
1. **Decidido (28/11/2026), diferente da proposta:** não criar o status `CANCELAMENTO_AGENDADO`. A assinatura continua `ATIVA` com as colunas `cancelamento_agendado_em` e `cancelamento_agendado_por` preenchidas. Motivo: assim, "uma assinatura ativa por cliente" (P07) é garantida por um índice que olha só `ATIVA`, e qualquer regra que hoje pergunta "está ativa?" continua certa sem conhecer um segundo status. Enquanto houver cancelamento agendado, a assinatura não pode ser renovada. No fim do ciclo, o job (ou a contratação seguinte, ver P07) passa para `CANCELADA`.
2. **Decidido (28/11/2026):** agendamentos feitos antes do cancelamento e dentro do ciclo permanecem agendados, pois o ciclo já foi pago. Depois de cancelar, o cliente também pode fazer novos agendamentos com a assinatura até o fim do ciclo, nas regras normais.
3. **Decidido (28/11/2026):** sim. O admin pode desfazer o cancelamento antes do fim do ciclo: limpa `cancelamento_agendado_em` e `cancelamento_agendado_por`, com registro em `auditoria`.
