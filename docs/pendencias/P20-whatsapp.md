# P20 — WhatsApp como canal

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
WhatsApp costuma ter melhor entrega no Brasil. A API oficial da Meta tem mensagens de autenticação cobradas por mensagem, exige conta business verificada e template aprovado. SMS é mais simples de integrar.

## Proposta
SMS no MVP, com interface de envio genérica (`CanalVerificacao`) para trocar ou somar WhatsApp depois. Comparar custos antes da decisão final.

## Decisão
SMS no MVP, atrás da interface genérica `CanalVerificacao`. WhatsApp registrado como próximo passo depois do MVP (SPEC 11), após comparar custos.
