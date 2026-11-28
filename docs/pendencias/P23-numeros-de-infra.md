# P23 — Números de infraestrutura

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

| Item | O que é | Proposta |
|---|---|---|
| Homologação | Ambiente de testes separado | Sim, pequeno, banco próprio |
| RPO | Quanto dado pode ser perdido | 5 min (backup automático RDS) |
| RTO | Em quanto tempo volta | Algumas horas |
| Retenção de backup | Dias | 7 |
| Retenção de logs | Dias | 30; auditoria ~5 anos |
| Disponibilidade | Tempo no ar | 99% (~7h fora/mês), sem plantão |
| EC2 ou ECS | Servidor ou contêiner gerenciado | ECS Fargate, 1 instância + ShedLock |
| Custo mensal | — | Estimar com a infra definida |

## Decisão
Números de produção da proposta aceitos (RPO 5 min, RTO de algumas horas, backup 7 dias, logs 30 dias, auditoria ~5 anos, 99% sem plantão, ECS Fargate com 1 instância + ShedLock).
Na fase pessoal (P08): um único ambiente barato. Homologação separada e estimativa de custo mensal entram quando houver cliente.

## Revisão (28/11/2026)
Infra trocada para uma VPS Hostinger em São Paulo com Docker Compose ([ADR-0014](../adr/0014-infra-vps-hostinger.md)). Os números continuam os mesmos:
- RPO de 5 min: pgBackRest com WAL contínuo (`archive_timeout` de 60 s) num bucket S3 sa-east-1, no lugar do backup automático do RDS.
- Backup de 7 dias, RTO de algumas horas (nova VPS pelo OpenTofu + restauração), logs de 30 dias (`journald`), 99% sem plantão.
- "EC2 ou ECS": nenhum dos dois. Uma VPS KVM 1 na fase pessoal, com a API em 1 instância + ShedLock; a homologação será uma segunda VPS.
