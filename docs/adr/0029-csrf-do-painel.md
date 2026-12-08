# 0029 — CSRF do painel: o cookie de acesso vira Bearer depois do filtro de CSRF

**Status:** Aceito · **Data:** 2026-12-08 · **Substitui em parte:** [ADR-0015](0015-sessao-implementacao.md) (só o item "Leitura do token")

## Contexto
O ADR-0015 mandou ler o token de acesso do cabeçalho Bearer **ou** do cookie `bf_acesso`, pelo `BearerTokenResolver`, e conferir o CSRF nas requisições que mudam estado com cookie de sessão. O E2E do painel (`sessao.spec.ts`) mostrou dois defeitos, reproduzidos em `CsrfDoPainelIT`:
- **CSRF não conferido:** o resource server do Spring Security dispensa o CSRF de toda requisição em que o `BearerTokenResolver` acha um token. Como o resolvedor achava o token no cookie, um POST do painel sem `X-XSRF-TOKEN` era aceito (201).
- **`XSRF-TOKEN` apagado:** a cada autenticação bem-sucedida, a estratégia de sessão padrão (`CsrfAuthenticationStrategy`) troca o token CSRF. Sem sessão HTTP, isso vira um `Set-Cookie: XSRF-TOKEN=; Max-Age=0` em toda resposta autenticada. O painel ficava sem token para a renovação, que respondia 403, e a sessão caía.

## Decisão
- O `BearerTokenResolver` lê **só** o cabeçalho `Authorization`.
- Um filtro (`CookieDeAcessoComoBearer`), colocado antes do `BearerTokenAuthenticationFilter` e portanto depois do `CsrfFilter`, põe o valor do `bf_acesso` no cabeçalho `Authorization` quando a requisição não tem um. Nas rotas públicas não faz nada, como antes: um cookie vencido não impede de entrar de novo.
- O CSRF usa `NullAuthenticatedSessionStrategy`: o `XSRF-TOKEN` só muda no login e na renovação, gravado pela própria API (ADR-0015), e nunca é apagado por uma resposta comum.
- A regra de quando conferir o CSRF (muda estado, cookie de sessão, sem `Authorization` na requisição original) não muda. O app, com Bearer de verdade, continua fora.

## Consequências
- O CSRF do painel passa a valer de fato: POST, PUT, PATCH e DELETE com cookie e sem o cabeçalho certo respondem 403 `SEM_PERMISSAO`.
- O token CSRF dura a sessão do painel (até a renovação seguinte), o que basta: ele não protege nada sozinho, só prova que a requisição saiu do painel, que lê o cookie no mesmo site.
- Regressão: `CsrfDoPainelIT` na API e os três testes de `sessao.spec.ts` no E2E, que estavam marcados como falha esperada.
