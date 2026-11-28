# 0013 — Autenticação própria com janela de tolerância no refresh

**Status:** Aceito · **Data:** 2026-11-28 · **Substitui:** [ADR-0006](0006-autenticacao.md)

## Contexto
O ADR-0006 revoga a família inteira de tokens quando um token de renovação já trocado volta a aparecer (sinal de roubo). Duas abas do painel ou duas requisições do app que renovam ao mesmo tempo disparam essa regra e derrubam uma sessão legítima (risco 3 do [ADR-0012](0012-idempotencia.md)).

## Decisão
Mantém tudo o que o ADR-0006 decidiu:
- JWT de acesso de 15 minutos, assinado pela própria API (EdDSA, `kid` para rotação, chave no SSM) e validado como resource server do Spring Security.
- Token de renovação opaco, guardado só em hash em `token_renovacao`, com rotação a cada uso: 30 dias no app, 12 horas no painel.
- Painel: cookies `httpOnly; Secure; SameSite=Strict` + CSRF. App: Bearer, tokens no SecureStore.
- Argon2id para senhas; HMAC-SHA256 com segredo do servidor para os códigos SMS.

E acrescenta:
- **Refresh em voo único nos fronts**: uma única promise de renovação compartilhada; as requisições que recebem 401 esperam por ela em vez de renovar de novo. No painel, a coordenação entre abas usa a Web Locks API (`navigator.locks`).
- **Janela de tolerância de 30 s no servidor**: o token já trocado volta a aparecer dentro de 30 s após o `usado_em`, a família não está revogada e o canal é o mesmo → emite um novo par na **mesma família**, sem revogar. Fora da janela, a reutilização revoga a família como antes.
- Como guardamos só o hash, não é possível devolver o mesmo par já emitido; por isso a tolerância emite um par novo. Cada token emitido continua de uso único.

## Alternativas consideradas
- **Só voo único no front**: não cobre duas abas sem coordenação nem um app que reenvia após timeout.
- **Só tolerância no servidor**: funciona, mas multiplica tokens na família sem necessidade.
- **Guardar o par emitido (cifrado) para devolvê-lo na janela**: mais um segredo para proteger, sem ganho prático.

## Consequências
- Testes obrigatórios: refresh em paralelo dentro da janela (as duas sessões continuam válidas) e reutilização fora da janela (família revogada).
- Um ladrão que use o token roubado dentro de 30 s do uso legítimo não é detectado naquele momento. O risco é aceito: a família continua expirando e é revogada no logout e ao desativar o usuário.
- `token_renovacao` continua com `familia_id` e `usado_em`; nenhum campo novo.

> **Nota (2026-11-28):** sem SSM ([ADR-0014](0014-infra-vps-hostinger.md)), a chave privada do JWT fica no `.env` da VPS (`BLADEFLOW_JWT_CHAVE_PRIVADA`); a rotação por `kid` continua.
