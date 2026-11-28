# Padrões de banco de dados (PostgreSQL / Flyway)

Decisão em [ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md); idempotência em [ADR-0012](../adr/0012-idempotencia.md).

## Migrations
- Pasta `api/src/main/resources/db/migration`, arquivos `V<n>__<descricao_em_snake_case>.sql` (`V1__esquema_inicial.sql`, `V2__indice_agenda_por_dia.sql`).
- A `V1` começa com `CREATE EXTENSION IF NOT EXISTS btree_gist;` (necessária às restrições de exclusão).
- **Nunca editar uma migration já aplicada** em qualquer ambiente na nuvem; corrigir com uma nova. Localmente, antes do primeiro deploy, pode-se recriar o banco.
- Uma migration = uma mudança coerente. O DDL do PostgreSQL é transacional: uma migration que falha não deixa o esquema pela metade. Mudança destrutiva (remover coluna, mudar tipo) em duas etapas: primeiro o código para de usar, depois a migration remove.
- `CREATE INDEX CONCURRENTLY` não roda dentro de transação: quando for necessário em tabela grande, vai numa migration própria com `-- flyway:executeInTransaction=false`.
- Dados de referência (perfis, unidade demo) em migrations `V`; dados só de desenvolvimento em `api/src/main/resources/db/dev/` com `R__` carregado apenas no perfil `local`.
- O esquema é só do Flyway: Hibernate com `ddl-auto=validate`.

## Convenções
| Item | Regra | Exemplo |
|---|---|---|
| Tabela | singular, snake_case, português sem acento | `ciclo_assinatura` |
| Chave primária | `id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY` | |
| Chave estrangeira | `<tabela>_id`; restrição `fk_<tabela>_<referida>` | `fk_agendamento_barbeiro` |
| Índice | `idx_<tabela>_<colunas>` | `idx_agendamento_barbeiro_inicio` |
| Único | `uk_<tabela>_<colunas>` (inclusive os parciais) | `uk_assinatura_cliente_ativo` |
| Exclusão | `ex_<tabela>_<regra>` | `ex_agendamento_barbeiro` |
| Check | `ck_<tabela>_<regra>` | `ck_pagamento_alvo_unico` |
| Instante | `TIMESTAMPTZ`, sempre gravado e lido em UTC, sufixo `_em` | `criado_em`, `anulado_em` |
| Data civil | `DATE` (calendário de São Paulo) | `data_base`, `inicio` do ciclo |
| Hora de parede | `TIME` (sem fuso) | jornada `inicio` |
| Dinheiro | `NUMERIC(10,2)` | `preco_snapshot` |
| Booleano | `BOOLEAN NOT NULL DEFAULT` | `ativo` |
| Enumeração | `VARCHAR(30)` + `CHECK (col IN (...))`, nunca `CREATE TYPE ... AS ENUM` | `status` |
| JSON | `JSONB` | `auditoria.antes` |
| Autor | `<acao>_por BIGINT` → `usuario.id` | `registrado_por` |

- Banco criado com `ENCODING 'UTF8'`; comparação de texto sem acento ou sem caixa, quando precisar, por `lower()`/`unaccent` em índice de expressão, decidido caso a caso.
- Toda coluna `NOT NULL`, salvo quando a SPEC prevê nulo (e então o significado do nulo está no comentário da coluna).
- Toda FK tem índice (o PostgreSQL não cria sozinho). Sem `ON DELETE CASCADE` em dados financeiros, de agenda ou de auditoria; exclusão de conta é anonimização.
- `COMMENT ON COLUMN` nas colunas cujo significado não é óbvio (fim exclusivo, nulo = ilimitado).
- Sessão JDBC em UTC (`hibernate.jdbc.time_zone=UTC`); o fuso do servidor não importa.

## Índice único parcial ("no máximo um")
```sql
CREATE UNIQUE INDEX uk_assinatura_cliente_ativo ON assinatura (cliente_id) WHERE status = 'ATIVA';
CREATE UNIQUE INDEX uk_pagamento_agendamento_valido ON pagamento (agendamento_id) WHERE anulado_em IS NULL;
CREATE UNIQUE INDEX uk_pagamento_ciclo_valido ON pagamento (ciclo_assinatura_id) WHERE anulado_em IS NULL;
CREATE UNIQUE INDEX uk_usuario_telefone ON usuario (telefone) WHERE telefone_verificado OR senha_hash IS NULL;
```
A aplicação valida antes, para dar a mensagem clara; o índice é a garantia final.

## Restrição de exclusão (sem sobreposição)
```sql
-- agendamento
CONSTRAINT ex_agendamento_barbeiro EXCLUDE USING gist (
  barbeiro_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
) WHERE (status = 'AGENDADO'),
CONSTRAINT ex_agendamento_cliente EXCLUDE USING gist (
  cliente_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
) WHERE (status = 'AGENDADO'),
CONSTRAINT ck_agendamento_intervalo CHECK (fim > inicio)

-- ciclo_assinatura
CONSTRAINT ex_ciclo_assinatura_intervalo EXCLUDE USING gist (
  assinatura_id WITH =, daterange(inicio, fim, '[)') WITH &&
),
CONSTRAINT ck_ciclo_assinatura_intervalo CHECK (fim > inicio)
```
- O intervalo é sempre `[inicio, fim)`: um atendimento que termina às 10:00 não conflita com outro que começa às 10:00.
- `barbeiro_id` nulo não conflita (agendamento sem barbeiro após redistribuição).
- As restrições não substituem o `FOR UPDATE`: o lock serializa e dá a mensagem certa; a exclusão é a rede de segurança.

## Consultas de concorrência
- Ordem de locks fixa para evitar deadlock: cliente → barbeiros em ordem crescente de id → saldos.
- Sobreposição: `inicio < :fim AND fim > :inicio AND status = 'AGENDADO'`, numa consulta **depois** do `FOR UPDATE`, na mesma transação.
- Isolamento padrão do PostgreSQL (`READ COMMITTED`): cada instrução vê o que já foi confirmado, por isso a checagem após o lock enxerga a reserva que estava sendo feita enquanto se esperava. A correção vem do lock explícito e das restrições, não do nível de isolamento.
- Índices que sustentam a agenda: `(barbeiro_id, inicio)`, `(cliente_id, inicio)`, `(unidade_id, inicio)`, `(status, fim)` para o job de `NAO_ATUALIZADO`. Os índices GiST das restrições de exclusão também atendem consultas por intervalo.

## Transições de estado e idempotência ([ADR-0012](../adr/0012-idempotencia.md))
- Toda transição é um `UPDATE` com o estado esperado no `WHERE`, e o número de linhas alteradas decide se há efeito:
  ```sql
  UPDATE agendamento SET status = 'CANCELADO', cancelado_em = :agora, ...
  WHERE id = :id AND status IN ('AGENDADO', 'NAO_ATUALIZADO');
  ```
- Jobs usam a condição completa na própria instrução e não abortam o lote quando uma linha já foi tratada.
- Inserção idempotente por chave: `INSERT ... ON CONFLICT (chave) DO NOTHING` e checagem das linhas inseridas (notificação).
- `notificacao.chave VARCHAR(120) NOT NULL` com `uk_notificacao_chave`.
- `chave_idempotencia`: id, usuario_id, chave (`UUID`), operacao, hash_corpo, recurso_id, criado_em, expira_em; `UNIQUE (usuario_id, chave)`; índice em `expira_em` para a limpeza diária.

## Tabelas de infraestrutura
Criadas por migration, como as demais: `shedlock` (ShedLock), `event_publication` (registro de eventos do Spring Modulith), `bucket4j` (limites de envio), com os esquemas de PostgreSQL de cada biblioteca. Não são editadas pela aplicação fora das bibliotecas. `chave_idempotencia` é nossa, mas também é técnica.
