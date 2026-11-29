# P32 — Cadastro pelo app, provedor de SMS, teto e aceite de termos

**Status:** Decidido (29/11/2026) · **Bloqueia o banco:** Sim (V4: tipo `ALERTA_SISTEMA` e índices do cadastro)

## Contexto
A identidade, parte 2, implementa o cadastro pelo app, o código SMS e a recuperação de senha (SPEC 3.2, P19). Ficaram em aberto:
- o provedor de SMS, que a P19 deixou para escolher na implementação;
- como responder ao cadastro de um número que já tem conta;
- como avisar o ADMIN quando o teto diário de SMS é atingido;
- de onde vem a versão dos termos aceita no cadastro (LGPD, SPEC 7).

## Decisão
1. **Sem provedor por enquanto** (fase pessoal, P08): só a interface `CanalVerificacao`.
   - `bladeflow.sms.canal=falso` nos perfis local e test: a mensagem vai para o log, com o telefone mascarado (`***-7777`).
   - Padrão `desligado`: todo pedido de código responde **503 `ENVIO_INDISPONIVEL`**, sem gravar nem gastar limites.
   - O provedor real entra num PR próprio, quando houver teste com telefone de verdade ou cliente.
2. **Número que já tem conta** (confirmada ou criada pela recepção):
   - o cadastro responde igual a qualquer outro: 202 "Se o número puder ser cadastrado, enviamos um código por SMS.";
   - o SMS enviado orienta: "BladeFlow: este número já tem conta. No app, toque em "Esqueci minha senha" para entrar.";
   - nada é criado. Não revela quais números têm conta.
3. **Teto diário** (300 SMS no dia de São Paulo, `BLADEFLOW_SMS_TETO`):
   - atingido, os pedidos recebem 503 `ENVIO_INDISPONIVEL`;
   - no primeiro pedido recusado do dia, cada ADMIN ativo recebe uma notificação no painel (tipo `ALERTA_SISTEMA`, uma por dia) e sai um log ERROR;
   - no dia seguinte os envios voltam sozinhos.
4. **Termos:** a versão atual vem de `BLADEFLOW_TERMOS_VERSAO` (padrão `2026-12`) e é exposta em `GET /v1/config/termos`.
   - O cadastro só aceita essa versão; outra responde 422 `TERMOS_DESATUALIZADOS`.
   - O aceite vai para `aceite_termos`. Pedir novo aceite ao trocar a versão fica para um PR futuro.
5. **Confirmações por código** (decidido na revisão do PR): 20 por minuto por IP e 5 falhas em 15 min por telefone, iguais com e sem conta, com 429 `LIMITE_TENTATIVAS`. O envio do SMS passa a ser assíncrono no PR do provedor, para o tempo de resposta não revelar a conta.

Refletido na SPEC 3.2 e 7 (v1.20), no ADR-0017 e em `docs/padroes/api.md`.
