# 0006 — Autenticação própria: JWT curto + token de renovação no banco

**Status:** Substituído por [ADR-0013](0013-autenticacao.md) · **Data:** 2026-11-28

## Contexto
Login por telefone e senha com verificação por SMS (SPEC 3.2), perfis N:N e a exigência de revogar o acesso de quem é desligado (P18).

## Decisão
- A própria API emite um JWT de acesso de 15 minutos, assinado com chave assimétrica (EdDSA, com `kid` para rotação) guardada no SSM, e o valida como resource server do Spring Security.
- Token de renovação opaco e aleatório, guardado só em hash em `token_renovacao`, com rotação a cada uso. Reutilizar um token já trocado revoga toda a família (sinal de roubo). Duração: 30 dias no app, 12 horas no painel.
- Painel: cookies `httpOnly; Secure; SameSite=Strict` + proteção CSRF. App: Bearer, tokens no SecureStore.
- Senhas com Argon2id; códigos SMS com HMAC-SHA256 e segredo do servidor.

## Alternativas consideradas
- **Provedor gerenciado (Cognito, Auth0, Keycloak)**: dificultaria o fluxo por telefone com cadastro pela recepção e os limites anti-fraude próprios, e traz custo ou um servidor extra.
- **Sessão em servidor (cookie de sessão)**: simples para o painel, ruim para o app e para mais de uma instância.

## Consequências
- Somos responsáveis pela segurança do fluxo: testes de expiração, revogação e reutilização são obrigatórios.
- `token_renovacao` precisa de `familia_id` para a revogação em cadeia.
