# 0014 — VPS Hostinger em São Paulo com Docker Compose; backup contínuo no S3 sa-east-1

**Status:** Aceito · **Data:** 2026-11-28 · **Substitui:** [ADR-0009](0009-infra-aws-opentofu.md)

## Contexto
O ADR-0009 colocou a API no ECS Fargate, o banco no RDS e o painel em S3 + CloudFront. Para uma barbearia com duas unidades, isso custa algo entre US$ 50 e 70 por mês só de custos fixos (ALB, RDS, Fargate, IPv4 público), e boa parte desse custo paga por escala que o sistema não precisa. O usuário decidiu usar uma VPS da Hostinger em todas as fases. Restrições que continuam valendo:

- **P10**: dados em São Paulo. A Hostinger tem datacenter de VPS em São Paulo.
- **P23**: perda máxima de 5 minutos de dados, backup de 7 dias, volta em algumas horas, logs de 30 dias, 99% sem plantão. Um único servidor basta para os 99%.
- **P08**: infra descrita em código, recriável na conta do cliente sem retrabalho. A Hostinger tem API pública e o provider oficial `hostinger/hostinger` para OpenTofu/Terraform.

## Decisão

### Servidor
- **Uma VPS Hostinger KVM 1** (1 vCPU, 4 GB de RAM) no datacenter de **São Paulo**, com Ubuntu LTS. Para crescer, basta subir de plano pelo painel.
- **Docker Compose** com três serviços numa rede interna:
  - **caddy**: HTTPS automático (Let's Encrypt), proxy de `/v1` para a API e entrega dos arquivos estáticos do painel. Substitui o ALB, o ACM e o S3 + CloudFront.
  - **api**: imagem da API, construída no CI; limite de memória do contêiner ~1,2 GB e heap ~768 MB.
  - **postgres**: PostgreSQL na mesma versão maior dos testes, com pgBackRest instalado na imagem; `shared_buffers` ~512 MB. A porta nunca é exposta para fora da rede do Compose.
- Swap de 2 GB, como folga para picos.

### Backup ([P23](../pendencias/P23-numeros-de-infra.md))
- **pgBackRest para um bucket S3 em sa-east-1**, a única peça que fica na AWS. Os dados continuam em São Paulo (P10).
  - O WAL é arquivado de forma contínua (`archive_command`), com `archive_timeout = 60s`: a perda máxima fica bem abaixo de 5 minutos.
  - Backup completo semanal e diferencial diário, com retenção suficiente para restaurar qualquer ponto dos últimos 7 dias.
  - O repositório é cifrado pelo pgBackRest (`repo1-cipher-type = aes-256-cbc`), além da criptografia do S3.
  - O acesso é por um usuário IAM que só pode ler e gravar nesse bucket; a chave fica no `.env` da VPS.
- O snapshot da VPS na Hostinger é só um complemento; ele não atende a perda máxima de 5 minutos.
- A restauração para um ponto no tempo é testada antes de ir para produção e depois a cada 6 meses, seguindo um roteiro escrito em `infra/README.md`.

### Infra como código (P08)
- **OpenTofu** com o provider `hostinger/hostinger` (VPS, plano, datacenter, chave SSH, script pós-instalação e DNS, se o domínio estiver na Hostinger) e o provider `aws` (bucket de backup, usuário IAM e bucket do estado do OpenTofu, todos em sa-east-1).
- **Script pós-instalação (cloud-init)** versionado:
  - instala o Docker;
  - cria o usuário `deploy`;
  - SSH só por chave, sem login de root;
  - `ufw` liberando apenas 22, 80 e 443, mais o firewall da Hostinger;
  - `fail2ban`;
  - atualizações automáticas de segurança, com reinício às 04:00.
- `compose.yaml`, `Caddyfile` e as configurações do Postgres e do pgBackRest ficam versionados em `infra/vps/`.

### Segredos
- Os segredos (senha do banco, chave JWT, segredo HMAC, chave do SMS, chave do usuário IAM do backup, chave do pgBackRest) ficam em `/opt/bladeflow/.env`, com permissão `600` e dono `deploy`.
- Os valores são postos à mão por SSH; nunca vão para o repositório nem para o estado do OpenTofu. A lista de nomes, sem valores, fica em `infra/vps/.env.exemplo`.

### Deploy
- O GitHub Actions constrói a imagem e a publica no **GHCR**, marcada com o SHA. Em seguida, entra por SSH como `deploy` (a chave fica nos secrets do GitHub) e roda `docker compose pull api && docker compose up -d`.
- O painel é construído no CI e copiado para o volume servido pelo Caddy.
- A API fica fora do ar por alguns segundos durante o reinício, o que é aceitável para 99% sem plantão. Deploys de rotina são feitos fora do horário de atendimento.
- As migrations rodam no início da aplicação (Flyway), como antes.

### Observabilidade (no lugar do CloudWatch)
- **Logs:** driver `journald` do Docker com `MaxRetentionSec=30day` (P23). Continuam em JSON e sem dado pessoal.
- **Disponibilidade:** um monitor externo gratuito consulta `/actuator/health/readiness` a cada minuto e alerta por e-mail.
- **Jobs e backup:** ao terminar, cada job e cada backup avisa um serviço de *heartbeat* (do tipo Healthchecks.io). Se o aviso não chegar no prazo, sai um e-mail. Isso cobre a falha silenciosa, que um alarme comum não pega.
- **Recursos:** gráficos de CPU, memória e disco no painel da Hostinger, mais um script no cron que avisa o *heartbeat* quando o disco passa de 80%.
- **Teto diário de SMS:** o alerta ao admin já vem da própria aplicação (SPEC 7).

### Ambientes
- `pessoal`: esta VPS, na conta Hostinger pessoal.
- `homologacao` (quando houver cliente): uma segunda KVM 1, com banco próprio (P23).
- `producao` (quando houver cliente): conta Hostinger e bucket S3 no nome da barbearia (P08), recriados pelos mesmos módulos.

## Alternativas consideradas
- **Manter a AWS (ADR-0009)**: gerenciado e escalável, mas com um custo fixo várias vezes maior que o da VPS para o mesmo tráfego.
- **Cloudflare R2 para o backup**: gratuito até 10 GB, mas fica fora do Brasil e exigiria mudar a P10.
- **Segunda VPS Hostinger para o backup**: mantém um fornecedor só, mas é mais um servidor para manter.
- **Ansible**: configura bem, mas não cria a VPS; o OpenTofu com cloud-init cobre os dois.
- **KVM 2 (2 vCPU, 8 GB)**: mais folga; fica como caminho de crescimento.
- **Kubernetes leve (k3s) ou Coolify**: mais peças do que um servidor só precisa.

## Consequências
- **Manutenção passa a ser nossa:** atualizações do sistema, do Docker e do PostgreSQL. As atualizações automáticas cobrem as de segurança; a troca de versão maior do PostgreSQL é planejada, com backup antes.
- **Um ponto único de falha:** se a VPS cair, o sistema cai. A meta de 99% (~7 h fora por mês) e a volta em algumas horas (nova VPS pelo OpenTofu + restauração do pgBackRest) aceitam isso.
- **Na fase pessoal, todo o sistema divide 1 vCPU:** a JVM demora mais para subir, e um relatório pesado compete com a agenda. Se a latência medida incomodar, sobe-se para a KVM 2.
- A AWS fica restrita a dois buckets S3 e um usuário IAM; não há OIDC nem recursos de computação.
- Os operadores de dados para a LGPD passam a ser a Hostinger (servidor) e a AWS (só os backups cifrados), além do SMS e da Expo.
