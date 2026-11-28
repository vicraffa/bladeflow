# 0011 — PostgreSQL e invariantes garantidas no banco

**Status:** Aceito · **Data:** 2026-11-28 · **Substitui:** [ADR-0003](0003-mysql-e-invariantes-no-banco.md)

## Contexto
O ADR-0003 escolheu o MySQL 8.4 porque a SPEC citava "MySQL 8". Na revisão técnica de 28/11, comparamos os bancos com as regras da SPEC:

- **Sem sobreposição** de agendamentos ativos por barbeiro e por conta (SPEC 4.1, 6.2). No MySQL, só a aplicação garante, com `FOR UPDATE` + checagem.
- **"No máximo um"** (assinatura ativa, pagamento válido, telefone). No MySQL, exige o contorno de coluna gerada + `UNIQUE`.
- **Ciclos `[inicio, fim)`** que não se sobrepõem (SPEC 4.4). No MySQL, só a aplicação garante.
- **DDL transacional**: no MySQL, uma migration que falha no meio deixa o esquema pela metade.

Ainda não há código; a troca custa só a documentação. O custo no RDS é o mesmo (`db.t4g.micro`), e Spring Modulith, ShedLock, Bucket4j, Flyway e Testcontainers suportam PostgreSQL.

## Decisão
- **PostgreSQL** (versão mais recente com suporte no RDS sa-east-1; esperado: 18) em todos os ambientes: Docker local, Testcontainers e RDS.
- **Lock pessimista mantido** (SPEC 6.2): `SELECT ... FOR UPDATE` na ordem cliente → barbeiros por id crescente → saldos, antes de checar a sobreposição e inserir. Ele dá a mensagem de erro clara e serializa as reservas concorrentes.
- **Restrição de exclusão como garantia final** (extensão `btree_gist`, criada na migration V1):
  ```sql
  CONSTRAINT ex_agendamento_barbeiro EXCLUDE USING gist (
    barbeiro_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
  ) WHERE (status = 'AGENDADO'),
  CONSTRAINT ex_agendamento_cliente EXCLUDE USING gist (
    cliente_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
  ) WHERE (status = 'AGENDADO')
  ```
  e, em `ciclo_assinatura`, `EXCLUDE USING gist (assinatura_id WITH =, daterange(inicio, fim, '[)') WITH &&)`. `barbeiro_id` nulo (agendamento sem barbeiro após redistribuição) não conflita.
- **"No máximo um" por índice único parcial**, no lugar das colunas geradas:
  ```sql
  CREATE UNIQUE INDEX uk_assinatura_cliente_ativo ON assinatura (cliente_id) WHERE status = 'ATIVA';
  CREATE UNIQUE INDEX uk_pagamento_agendamento_valido ON pagamento (agendamento_id) WHERE anulado_em IS NULL;
  CREATE UNIQUE INDEX uk_pagamento_ciclo_valido ON pagamento (ciclo_assinatura_id) WHERE anulado_em IS NULL;
  CREATE UNIQUE INDEX uk_usuario_telefone ON usuario (telefone) WHERE telefone_verificado OR senha_hash IS NULL;
  ```
- Crédito por **`UPDATE` condicional** em `saldo_ciclo`, como antes.
- O tradutor de erros (`compartilhado`) converte `23P01` (exclusão) e `23505` (único) pelo nome da restrição no `codigo` de 409 correspondente (`HORARIO_INDISPONIVEL`, `AGENDAMENTO_SOBREPOSTO_CONTA`, `ASSINATURA_ATIVA_EXISTENTE`, `PAGAMENTO_JA_REGISTRADO`...). Em uso normal, a aplicação já recusa antes, e esse caminho só é visto se a checagem falhar.
- Isolamento padrão (`READ COMMITTED`). A checagem de sobreposição é uma consulta separada, feita **depois** do `FOR UPDATE`, e por isso enxerga o que foi confirmado enquanto se esperava o lock.
- Enumerações em `VARCHAR` + `CHECK`; `ddl-auto=validate`, esquema só pelo Flyway.

## Alternativas consideradas
- **Manter o MySQL 8.4**: funciona, mas as invariantes de intervalo ficam só na aplicação e o "no máximo um" depende de um contorno.
- **PostgreSQL sem restrições de exclusão**: mais simples, mas desperdiça a principal vantagem para esta SPEC.
- **SQLite**: um escritor por vez e disco efêmero no Fargate.
- **NoSQL (DynamoDB etc.)**: as regras são relacionais e transacionais.
- **Aurora Serverless v2**: custo mínimo maior que o do RDS para um ambiente pequeno.

## Consequências
- Testes de banco em PostgreSQL real (Testcontainers), nunca H2.
- O teste de concorrência ganha um caso que insere direto pelo repositório, sem passar pelo caso de uso, para provar que a restrição de exclusão recusa a sobreposição.
- Instantes em `TIMESTAMPTZ` (o ADR-0004 continua valendo: tudo em UTC).
- As colunas geradas `telefone_unico`, `cliente_ativo_id`, `agendamento_valido_id` e `ciclo_valido_id` deixam de existir no modelo.

> **Nota (2026-11-28):** sem a AWS como plataforma ([ADR-0014](0014-infra-vps-hostinger.md)), a versão deixa de depender do RDS: **PostgreSQL 18** em contêiner na VPS, no Docker local e no Testcontainers. O restante desta decisão não muda.
