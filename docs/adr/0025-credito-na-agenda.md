# 0025 — Crédito na agenda: API pública do assinatura, reserva condicional e uso pela porta da agenda

**Status:** Aceito · **Data:** 2026-11-30

## Contexto
A reserva precisa consumir crédito na mesma transação (ARQUITETURA 5, passo 5), o cancelamento precisa devolver, e a assinatura precisa mostrar reservado e usado, que dependem do status dos agendamentos. A ARQUITETURA fixa `agenda → assinatura`.

## Decisão
- **`assinatura.CreditosDaAgenda`** (API pública, pacote raiz): `cobertura(cliente, data)`, `reservar(saldo)` e `devolver(saldo)`.
  - Reserva: `UPDATE saldo_ciclo SET quantidade_usada = quantidade_usada + 1 WHERE id = ? AND quantidade_total IS NOT NULL AND quantidade_usada < quantidade_total` (CLAUDE.md: consumo só por `UPDATE` condicional). 0 linhas num saldo com total → 409 `SALDO_INSUFICIENTE` e rollback de tudo. Ilimitado não muda o saldo.
  - Devolução: `quantidade_usada - 1 WHERE quantidade_usada > 0`, chamada só para os itens que o `UPDATE ... RETURNING` em `agendamento_item` marcou agora (`credito_devolvido_em IS NULL`): o mesmo crédito nunca volta duas vezes.
- **Ordem na criação:** travas cliente → barbeiros, conferências de horário e de conta, limite de futuros, reserva dos saldos, grava. A trava do cliente serializa as reservas da mesma conta; o `CHECK` do saldo (`quantidade_usada <= quantidade_total`) é a garantia final.
- **Porta `assinatura.UsoDosSaldos`**, implementada pelo `agenda` (`UsoDosSaldosDaAgenda`), conta reservado e usado nos itens; mesmo padrão dos ADR-0023 e 0024.
- **`valorDevido`** no agendamento já considera o desconto (SPEC 4.5), para o PR de pagamentos.

## Alternativas consideradas
- **Guardar reservado e usado em colunas do saldo:** duas fontes da mesma verdade; o status do agendamento já diz.
- **Virar avulso sozinho quando falta crédito:** o cliente poderia ser cobrado sem perceber (P37).
- **Travar o saldo com `SELECT ... FOR UPDATE`:** o `UPDATE` condicional já é atômico e é a regra do projeto.

## Consequências
- Testes obrigatórios: `CreditoNaAgendaIT` (com o último crédito disputado) e `DevolucaoDeCreditoIT`.
- O PR de pagamentos usa o `valorDevido` e a cobertura dos itens.
