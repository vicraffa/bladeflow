# P15 — Múltiplos pagamentos, desconto, gorjeta e correção

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim

## Perguntas e proposta
| Tema | Pergunta | Proposta |
|---|---|---|
| Pagamento dividido | Ex.: R$ 30 Pix + R$ 30 dinheiro | Permitir vários pagamentos por atendimento |
| Desconto | Cobrar menos que o preço | Guardar preço previsto e valor pago, motivo opcional |
| Gorjeta | Entra no faturamento? | Campo separado, fora do faturamento |
| Correção | Valor digitado errado | Atendente e admin corrigem, com auditoria |

## Decisão
| Tema | Modelo |
|---|---|
| Pagamento dividido | **Não permitido** (cliente, 28/11/2026). Cada agendamento tem no máximo um pagamento válido, com uma única forma. O mesmo vale para o ciclo de assinatura. Garantido por colunas geradas com `UNIQUE` que ignoram pagamentos anulados. |
| Desconto | `agendamento.desconto` (padrão 0) e `agendamento.motivo_desconto` (opcional). Preço previsto = soma de `agendamento_item.preco_snapshot` dos itens avulsos; não é guardado de novo. Devido = previsto − desconto. O `valor` do pagamento deve ser igual ao devido. |
| Gorjeta | `pagamento.gorjeta` (padrão 0), na mesma forma do pagamento. Fora do faturamento, atribuída ao barbeiro do agendamento. |
| Correção | Edição com registro em `auditoria`. Lançamento errado é anulado (`anulado_em`, `anulado_por`, `motivo_anulacao`), nunca apagado; depois disso pode ser lançado um novo. Anulados não entram em totais. |

Quitação: existe um pagamento não anulado. A lista de pendências do painel usa essa regra.

Também removido `ciclo_assinatura.pagamento_id`: a ligação fica só em `pagamento.ciclo_assinatura_id`, sem referência duplicada nos dois sentidos.

Refletido na SPEC 3.1, 4.5 e 5.

> **Nota técnica (2026-11-28):** o banco passou a ser o PostgreSQL ([ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md)). As colunas geradas + `UNIQUE` citadas aqui viraram índices únicos parciais (`WHERE anulado_em IS NULL`). A decisão de negócio não muda.
