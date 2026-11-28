# P06 — Duração do plano em meses

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim

## Contexto
Decidido: o plano mensal vai do dia da contratação até o fim do período, no fuso de São Paulo. Com `duracao_dias = 30`, o ciclo escorrega em relação ao dia do mês.

## Perguntas
1. A duração do plano passa a ser em meses?
2. Contratado em 31/01, vence em 28/02 (ou 29/02)?
3. O último dia é inclusivo (vale até 23:59 do dia de vencimento)?

## Proposta
1. Sim, `duracao_meses`. 2. Sim, último dia do mês quando o dia não existir. 3. Fim exclusivo: o ciclo vale até o dia anterior ao mesmo dia do mês seguinte, às 23:59.

## Problema encontrado na proposta
As respostas 2 e 3 se contradiziam: "31/01 vence em 28/02" e "vale até o dia anterior ao mesmo dia do mês seguinte" levariam a validade até 27/02. Calcular cada ciclo a partir do fim do anterior também faria o vencimento escorregar (31/01 → 28/02 → 28/03 → ...).

## Decisão
1. `plano.duracao_meses`.
2. Ciclo como intervalo de datas `[inicio, fim)`, fim exclusivo, fuso de São Paulo. Vale do início de `inicio` até 23:59 do dia anterior a `fim`.
3. `fim` do ciclo N = `assinatura.data_base` + N × `duracao_meses`, ajustado ao último dia do mês quando o dia não existir (`LocalDate.plusMonths`). Sempre a partir da `data_base`, nunca do ciclo anterior. Ex.: 31/01 → 31/01–28/02, 28/02–31/03, 31/03–30/04.
4. "Dia do vencimento" (avisos, exibição no app) = `fim` − 1 dia.
5. Renovar uma assinatura `EXPIRADA` redefine a `data_base`.

Refletido na SPEC 4.4, 4.6 e 5.
