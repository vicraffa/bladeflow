# P18 — Sessão, tokens e 2FA

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Sem refresh e revogação, o token de um usuário desligado continua válido até expirar.

## Proposta
- Token de acesso de 15 minutos.
- Token de renovação guardado no banco (hash), revogado ao desativar o usuário ou no logout.
- Painel: tokens em cookie httpOnly, Secure, SameSite. App: Expo SecureStore.
- 2FA do admin: opcional no MVP, obrigatório depois.

## Perguntas
1. Aprova a proposta?
2. Duração do token de renovação (sugestão: 30 dias no app, 12 horas no painel)?

## Decisão
Proposta aceita.
- Token de acesso: 15 minutos.
- Token de renovação guardado no banco (hash), revogado no logout e ao desativar o usuário. Duração: 30 dias no app, 12 horas no painel.
- Painel: cookie httpOnly, Secure, SameSite. App: Expo SecureStore.
- 2FA do admin: opcional no MVP, obrigatório depois.

## Revisão (28/11/2026): duração
A decisão não dizia se a duração recomeça a cada renovação. Ao implementar ([ADR-0015](../adr/0015-sessao-implementacao.md)), ficou assim:
- **App: 30 dias deslizantes.** Cada renovação dá mais 30 dias. O cliente que usa o app ao menos uma vez por mês não precisa entrar de novo.
- **Painel: 12 horas fixas a partir do login.** É o turno: a renovação não estende, e depois de 12 h a pessoa entra de novo.
