# P21 — Jobs com mais de uma instância

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não (ShedLock cria uma tabela)

## Contexto
`@Scheduled` roda em todas as cópias da API: com 2 instâncias, lembrete sai em dobro e expiração roda em paralelo.

## Opções
- (a) Uma instância só (se cair, jobs param).
- (b) ShedLock: trava em tabela do MySQL; só uma instância executa.
- (c) EventBridge Scheduler da AWS chamando um endpoint.

## Proposta
(b). Em qualquer opção: validação de agendamento usa as datas do ciclo, e falha de job gera alerta no CloudWatch.

## Decisão
Opção (b): ShedLock com tabela no MySQL. Falha de job gera alerta no CloudWatch. A validação de agendamento continua usando as datas do ciclo, nunca o job.

> **Nota técnica (2026-11-28):** o banco passou a ser o PostgreSQL ([ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md)). As colunas geradas + `UNIQUE` citadas aqui viraram índices únicos parciais, e a tabela do ShedLock fica no PostgreSQL. A decisão de negócio não muda.

## Revisão (28/11/2026)
Sem CloudWatch ([ADR-0014](../adr/0014-infra-vps-hostinger.md)): cada execução bem-sucedida de job avisa um serviço de heartbeat, e a falta do aviso no prazo gera alerta por e-mail. ShedLock continua.
