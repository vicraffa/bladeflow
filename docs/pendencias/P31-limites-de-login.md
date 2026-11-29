# P31 — Limites de tentativa no login

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim (tabela `bucket4j`, V3)

## Contexto
A revisão automática do PR de sessão (#4) apontou que `/v1/auth/login` não tinha limite: toda requisição chegava ao Argon2, de propósito até para telefone inexistente, para o tempo de resposta não revelar quais telefones existem. Com isso:
- era possível tentar senhas sem parar contra um telefone;
- requisições simultâneas esgotavam a CPU e a memória da VPS. Cada verificação Argon2 usa cerca de 16 MB, e a VPS tem 1 vCPU e 4 GB.

A SPEC e a P19 só tinham limites para o envio de SMS.

## Decisão
Limites **na API e na borda**, checados **antes** do Argon2:
1. **Por IP:** 20 tentativas de login por minuto.
2. **Por telefone:** 5 falhas em 15 minutos bloqueiam esse telefone por até 15 minutos.
   - Login certo não gasta tentativa.
   - O limite vale também para telefone inexistente, para não revelar quais existem.
3. **Teto de verificações Argon2:** no máximo 4 ao mesmo tempo; quem passar disso espera até 2 s e depois é recusado.
4. **Resposta:** sempre **429 `LIMITE_TENTATIVAS`**, com o cabeçalho `Retry-After` e a mesma mensagem ("Muitas tentativas. Tente de novo em alguns minutos.").
5. **Contadores no PostgreSQL** (Bucket4j, tabela `bucket4j`): valem com mais de uma instância e sobrevivem a reinício. As chaves guardam só o **hash** do telefone e do IP.
6. **Borda (Caddy):** limite adicional por IP em `/v1/auth/*`, configurado no PR de infra (ADR-0016, `docs/padroes/infra.md`).

Refletido na SPEC 7 (v1.19), no ADR-0016 e em `docs/padroes/api.md`.
