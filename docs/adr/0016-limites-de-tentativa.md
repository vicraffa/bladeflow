# 0016 — Limites de tentativa com Bucket4j sobre PostgreSQL, e na borda

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
O login verifica a senha com Argon2id. Cada verificação custa cerca de 16 MB de memória e alguns milissegundos de CPU, e a VPS tem 1 vCPU e 4 GB (ADR-0014). Ela acontece até para telefone inexistente, para o tempo de resposta não revelar quais existem. Sem limite, o login fica aberto a adivinhação de senha e a esgotamento de recursos (revisão do PR #4; números na P31). A P19 já previa o Bucket4j para o SMS.

## Decisão
- **Na API** (`compartilhado.limites.Limitador`), com **Bucket4j 8.23** e estado no **PostgreSQL** (tabela `bucket4j`, V3, via `SELECT ... FOR UPDATE`):
  - vale com mais de uma instância;
  - não zera no reinício;
  - o relógio do Bucket4j é o `Clock` da aplicação (ADR-0004), então os testes avançam o tempo.
- **Chaves sem dado pessoal:** `<finalidade>:<sha256(valor)>`, por exemplo `login-telefone:<hash>`. Telefone e IP nunca ficam em claro na tabela.
- **Ordem no login:**
  1. limite do IP, que gasta uma tentativa;
  2. normalização do telefone;
  3. bloqueio do telefone, que só consulta;
  4. busca do usuário;
  5. Argon2 dentro de um **semáforo de 4 vagas** (espera de até 2 s);
  6. falha registrada no telefone.
- **Transação:** a verificação de senha fica fora de transação, para não segurar conexão do banco durante a espera. Só a emissão da sessão é transacional.
- **Resposta:** 429 `LIMITE_TENTATIVAS` com `Retry-After` em segundos.
- **IP de origem:** `request.getRemoteAddr()`. Na nuvem, `server.forward-headers-strategy=native` faz o Tomcat usar o `X-Forwarded-For`, aceito só de proxies da rede interna (o Caddy na rede do Docker).
- **Limpeza:** um job de hora em hora apaga contadores vencidos (`expires_at`), com ShedLock.
- **Na borda (Caddy):** limite por IP em `/v1/auth/*`, como primeira barreira, antes de a requisição chegar à JVM. O Caddy padrão não tem rate limit, então a imagem é montada com `xcaddy` e o módulo `caddy-ratelimit`. É obrigatório no PR de infra (`docs/padroes/infra.md`).

## Alternativas consideradas
- **Só na borda:** não conhece o telefone (o limite por conta depende dele) e não roda nos testes do CI.
- **Contadores em memória:** mais simples, mas zeram ao reiniciar (um reinício desbloquearia o ataque) e não valem com mais de uma instância.
- **Bloqueio permanente da conta depois de N falhas:** deixaria um terceiro bloquear o cliente de propósito. O bloqueio temporário de 15 min é suficiente.

## Consequências
- O mesmo `Limitador` serve aos limites de SMS (P19) na parte 2 da identidade.
- Cada login faz até 3 operações no banco a mais (limite do IP, consulta e registro do telefone). O custo é aceitável no volume de uma barbearia.
- Testes obrigatórios:
  - `LimitesDeLoginIT`: bloqueio por telefone, liberação depois de 15 min, telefone inexistente, IP e nenhum dado em claro nas chaves;
  - `LimitesDeLoginTest`: teto de verificações simultâneas.
