# 0003 — MySQL 8.4 LTS e invariantes garantidas no banco

**Status:** Substituído por [ADR-0011](0011-postgresql-e-invariantes-no-banco.md) · **Data:** 2026-11-28

## Contexto
A SPEC fixa o MySQL 8 e o caminho simples de concorrência (SPEC 6.2). Várias regras são do tipo "no máximo um": assinatura ativa por cliente, pagamento válido por agendamento, telefone único. O MySQL 8.0 saiu do suporte padrão em abril de 2026.

## Decisão
- **MySQL 8.4 LTS** em todos os ambientes (Docker local, Testcontainers, RDS).
- Concorrência por **lock pessimista**: `SELECT ... FOR UPDATE` nas linhas do cliente e do(s) barbeiro(s), em ordem fixa, antes de checar a sobreposição e inserir.
- Crédito por **`UPDATE` condicional** em `saldo_ciclo`.
- Regras "no máximo um" por **coluna gerada `STORED` + `UNIQUE`**, o equivalente ao índice único parcial que o MySQL não tem. A aplicação valida antes, para dar uma mensagem clara; o banco é a garantia final.
- Enumerações em `VARCHAR` + `CHECK`; `ddl-auto=validate`, esquema só pelo Flyway.

## Alternativas consideradas
- **Lock otimista (`@Version`)**: não impede a sobreposição de intervalos entre linhas diferentes.
- **Restrição de exclusão por intervalo**: não existe no MySQL (existe no PostgreSQL).
- **Só validação na aplicação**: falha com duas requisições simultâneas.

## Consequências
- Testes de banco precisam de MySQL real (Testcontainers), nunca H2.
- A ordem de locks fica documentada e é respeitada para evitar deadlock.
- As colunas geradas aparecem no esquema e não são escritas pela aplicação.
