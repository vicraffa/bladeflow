# Padrões de infraestrutura (VPS Hostinger / OpenTofu / Docker Compose)

Decisão em [ADR-0014](../adr/0014-infra-vps-hostinger.md); topologia em [ARQUITETURA 6](../ARQUITETURA.md#6-infraestrutura-adr-0014).

## Estrutura
```
infra/
├── README.md          roteiros: criar ambiente, deploy manual, restaurar backup, trocar segredo
├── modulos/
│   ├── vps/           VPS Hostinger (plano, datacenter São Paulo, chave SSH, script pós-instalação), DNS
│   └── backup/        bucket S3 sa-east-1 do pgBackRest + usuário IAM restrito a ele
├── ambientes/
│   ├── pessoal/       main.tf chamando os módulos + terraform.tfvars
│   ├── homologacao/   (quando houver cliente)
│   └── producao/      (quando houver cliente)
├── bootstrap/         bucket S3 do estado do OpenTofu (aplicado uma vez, à mão)
└── vps/
    ├── pos-instalacao.sh   cloud-init: Docker, usuário deploy, SSH, ufw, fail2ban, atualizações automáticas, swap
    ├── compose.yaml        caddy, api, postgres
    ├── Caddyfile           HTTPS, /v1 → api, painel estático
    ├── crontab             tarefas do servidor (ver "Cron da VPS")
    ├── postgres/           Dockerfile (PostgreSQL + pgBackRest), postgresql.conf, pgbackrest.conf
    └── .env.exemplo        nomes das variáveis, sem valores
```

## Regras
- **OpenTofu** (CLI `tofu`), versão fixada em `.opentofu-version`; provedores (`hostinger/hostinger`, `hashicorp/aws`) com versão fixada e `.terraform.lock.hcl` versionado.
- Estado remoto no S3 (sa-east-1, versionado e criptografado) com lock nativo do S3; um estado por ambiente.
- Tudo em São Paulo (P10): datacenter da VPS e região `sa-east-1` dos buckets. Tags/rótulos `projeto = "bladeflow"`, `ambiente`, `gerenciado_por = "opentofu"` onde o provedor aceitar.
- Nenhum recurso criado à mão no painel da Hostinger ou no console da AWS, exceto o `bootstrap`. Se algo foi criado à mão para testar, é importado ou removido.
- Configuração da VPS só pelo script pós-instalação e pelos arquivos de `infra/vps/`; nada de ajuste manual que não esteja versionado.
- Segredos nunca no repositório nem no estado: ficam em `/opt/bladeflow/.env` (`600`, dono `deploy`), postos à mão por SSH, com o roteiro em `infra/README.md`.
- Nomes: `bladeflow-<ambiente>-<recurso>` (`bladeflow-pessoal-vps`, `bladeflow-pessoal-backup`).
- Mudança de infraestrutura passa por PR com `tofu plan` revisado.

## Servidor
- KVM 1 (1 vCPU, 4 GB) na fase pessoal; subir de plano pelo painel quando a latência medida pedir.
- Limites de memória no Compose: api ~1,2 GB (heap ~768 MB, `-XX:+UseSerialGC` em 1 vCPU), postgres ~1,2 GB (`shared_buffers` 512 MB), caddy 128 MB. Swap de 2 GB.
- Só o Caddy publica portas (80 e 443). O PostgreSQL não sai da rede interna; acesso de administração por túnel SSH.
- **Limite na borda (ADR-0016, P31; obrigatório):** a imagem do Caddy é montada com `xcaddy build --with github.com/mholt/caddy-ratelimit`. No `Caddyfile`, a rota `/v1/auth/*` fica limitada a 30 requisições por minuto por `{remote_host}`, com resposta 429. É a primeira barreira, antes da JVM; os limites por telefone e IP continuam na API.
- O Caddy encaminha o IP do cliente em `X-Forwarded-For`, e a API (perfil `nuvem`, `server.forward-headers-strategy=native`) só confia nesse cabeçalho vindo da rede interna.
- SSH só por chave, sem root, `fail2ban`; `ufw` + firewall da Hostinger com 22, 80 e 443.
- `unattended-upgrades` com reinício automático às 04:00 (São Paulo); `restart: unless-stopped` em todos os serviços.

## Backup e restauração (P23)
- pgBackRest com o repositório no S3 sa-east-1, cifrado (`aes-256-cbc`).
- WAL contínuo com `archive_timeout = 60s`; completo semanal (domingo 03:00) e diferencial diário (03:00); retenção de 7 dias de recuperação a um ponto no tempo.
- Cada backup avisa o *heartbeat*; falha ou atraso geram e-mail.
- Restauração: nova VPS pelo OpenTofu → `pgbackrest restore --type=time --target=...` → subir o Compose. Testada antes da produção e a cada 6 meses, com o tempo medido anotado no `infra/README.md`.

## Cron da VPS
Só tarefas do servidor, sem regra de negócio. Os jobs de negócio rodam na API ([ARQUITETURA, Jobs](../ARQUITETURA.md#jobs)). O arquivo `infra/vps/crontab` é versionado e instalado pelo script pós-instalação para o usuário `deploy`, com `CRON_TZ=America/Sao_Paulo`.

| Tarefa | Quando | Comando |
|---|---|---|
| Backup completo | domingo, 03:00 | `pgbackrest --type=full backup` no contêiner do postgres, e depois aviso ao *heartbeat* |
| Backup diferencial | segunda a sábado, 03:00 | `pgbackrest --type=diff backup`, e depois aviso ao *heartbeat* |
| Disco | a cada hora | script que avisa o *heartbeat* de alerta se o uso passar de 80% |
| Imagens antigas | domingo, 05:00 | `docker image prune -af --filter "until=168h"` |

- Cada linha avisa o *heartbeat* só em caso de sucesso (`comando && curl -fsS ...`); a ausência do aviso gera e-mail.
- Ficam fora do crontab: as atualizações de segurança (`unattended-upgrades`, do próprio Ubuntu) e a renovação do HTTPS (o Caddy renova sozinho).

## Custos (fase pessoal)
- Uma KVM 1 + centavos do S3 (backup e estado). Sem balanceador, sem IP pago à parte, sem NAT.
- Orçamento AWS (Budgets) com alerta por e-mail, para garantir que a conta AWS continue só com os buckets.

## Operação
- Deploy pelo GitHub Actions ([git-e-ci](git-e-ci.md)): imagem no GHCR → SSH → `docker compose pull api && docker compose up -d`, esperando `/actuator/health/readiness` responder; se não responder, volta para a imagem anterior.
- Migrations no início da aplicação (Flyway). Migration demorada roda antes, com `docker compose run --rm api` no modo de migração.
- Logs pelo driver `journald` com 30 dias de retenção (`MaxRetentionSec=30day`).
- Monitor externo em `/actuator/health/readiness` (1 min) e *heartbeat* para jobs, backup e disco acima de 80%.
- Atualização de versão maior do PostgreSQL: planejada, com backup completo antes e `pg_upgrade` ou dump e restauração, testada primeiro numa VPS descartável.
