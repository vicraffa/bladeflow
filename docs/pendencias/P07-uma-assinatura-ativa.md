# P07 — Uma assinatura ativa por cliente

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim

## Contexto
A resposta foi "apenas uma fatura ativa por cliente". Entendido como uma assinatura ativa.

## Perguntas
1. Confirma que é uma assinatura ativa por cliente?
2. Uma renovação antecipada (ciclo futuro já pago) conta como segunda assinatura?

## Proposta
1. Sim. 2. Não: o ciclo futuro pertence à mesma assinatura.

## Decisão
1. Sim, no máximo uma assinatura `ATIVA` por cliente.
2. Renovação antecipada não cria uma segunda assinatura: o ciclo futuro pertence à mesma.

### Como é garantido
- **No banco:** coluna gerada `cliente_ativo_id AS (CASE WHEN status = 'ATIVA' THEN cliente_id END) STORED` com `UNIQUE`. O MySQL não tem índice único parcial; esse é o equivalente. Vários `NULL` não conflitam, então o histórico de assinaturas expiradas e canceladas fica preservado.
- **Status único para "ativa":** o cancelamento agendado (P03) é uma coluna (`cancelamento_agendado_em`), não um status. Assim, o índice só precisa olhar `ATIVA` e não há como uma assinatura "quase cancelada" escapar da regra.
- **Na aplicação:** a contratação verifica antes e devolve um erro claro. O índice é a garantia final contra duas contratações simultâneas (ex.: dois admins).
- **Sem depender do job:** a contratação encerra, na mesma transação, qualquer assinatura `ATIVA` do cliente cujo último ciclo já terminou.

Refletido na SPEC 4.4, 4.6 e 5.

> **Nota técnica (2026-11-28):** o banco passou a ser o PostgreSQL ([ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md)). As colunas geradas + `UNIQUE` citadas aqui viraram índices únicos parciais, e a tabela do ShedLock fica no PostgreSQL. A decisão de negócio não muda.
