# 0019 — Painel: base do monorepo, versões, sessão no navegador e E2E com Playwright

**Status:** Aceito · **Data:** 2026-11-29

> Detalha o [ADR-0008](0008-frontends-e-monorepo.md). A parte do ADR-0008 sobre S3 + CloudFront já tinha sido substituída pelo [ADR-0014](0014-infra-vps-hostinger.md): o painel é servido pelo Caddy, na mesma origem da API.

## Contexto
A primeira leva do painel inclui a base do monorepo, o login, a recuperação de senha, o layout por perfil, os Cadastros ligados à API e os componentes da agenda só de apresentação. Na implementação foi preciso fixar:
- as versões;
- como os tipos do contrato chegam ao código;
- como a sessão por cookies funciona em desenvolvimento;
- como testar no navegador real sem tocar no banco local.

## Decisão
- **Workspaces pnpm** (`packageManager: pnpm@12.23.0`, Node 24 em `.nvmrc`): `painel`, `pacotes/api-client`, `pacotes/dominio` e `pacotes/config-eslint`. O `app` entra quando existir.
- **Versões fixas** (sem `^`), as estáveis de 29/11/2026:
  - React 19.3, React Router 8.5 em **modo biblioteca** (`createBrowserRouter`, sem o modo framework);
  - Vite 8.4, TypeScript 5.9.3;
  - TanStack Query 5.108, react-hook-form 7.92 com zod 4.6;
  - Tailwind 4.3 com shadcn/ui (Radix 1.8), lucide-react 1.83, Sonner 2.0;
  - Vitest 5.1, Testing Library, MSW 3.0 e `@playwright/test` 1.65;
  - ESLint 10 com typescript-eslint 8, e Prettier 3.10.

  O TypeScript fica na 5.9.3 por enquanto (provisório). Uma troca de major do TypeScript é um PR próprio, depois de conferir o suporte do typescript-eslint.
- **Tipos do contrato gerados, fora do git:** `pacotes/api-client/scripts/gerar.mjs` roda o `openapi-typescript` sobre o `openapi.json` versionado no `postinstall`, no `typecheck`, no `test` e no `build`. A fonte é o `openapi.json`, e o `api.yml` garante que ele acompanha a API.
  - Os contornos temporários para os defeitos do contrato saíram quando o PR #8 corrigiu a API.
  - `test/contrato.test.ts` é a regressão do lado do cliente: nenhuma operação pede `usuario`, toda operação tem 2xx, nenhuma resposta usa `*/*`, e os erros são Problem Details.
- **Mesma origem em desenvolvimento:** o proxy do Vite manda `/v1` para a API local. Assim, os cookies `SameSite=Strict` e o CSRF funcionam como em produção, onde o Caddy serve o painel e a API.
- **Sessão no navegador** (`painel/src/lib/sessao.ts`, ADR-0013 e ADR-0015):
  - o painel nunca lê token;
  - envia `X-XSRF-TOKEN`, lido do cookie `XSRF-TOKEN`, em POST, PUT, PATCH e DELETE, e relê o cookie na repetição, porque a renovação o troca;
  - um 401 dispara **uma** renovação: uma única promise na aba e `navigator.locks` (`bladeflow-refresh`) entre abas. A aba que esperou a trava e encontra uma renovação mais nova que o seu 401 não renova de novo;
  - a requisição é repetida uma vez; se a renovação falhar, a sessão termina e a pessoa volta ao login.
- **Fonte Inter empacotada** (`@fontsource-variable/inter`), sem CDN, para não expor o acesso a terceiros (LGPD).
- **Prévia dos componentes** em `/_previa`, atrás de `import.meta.env.DEV`: o import dinâmico sai do build de produção.
- **E2E com `@playwright/test`** em `painel/e2e`, rodado por `pnpm --filter painel e2e`:
  - um PostgreSQL 18 só do E2E (`e2e/compose.e2e.yaml`, porta 5433, dados em memória), criado e apagado a cada execução. Ele nunca toca no banco do `compose.yaml` (porta 5432);
  - o Playwright sobe a API (perfil local, porta 8082) e o painel em `vite dev` (porta 5180);
  - os dados de teste são criados pela própria API. O ADMIN inicial vem das variáveis `BLADEFLOW_ADMIN_INICIAL_*`.
- **CI:** `.github/workflows/fronts.yml`, no molde do `api.yml`: sem `paths` no gatilho e com detecção de mudança dentro do job. Roda `format:check`, `lint`, `typecheck`, `test` e `build`. O E2E entra no CI num PR seguinte.

## Alternativas consideradas
- **Versionar os tipos gerados:** um diff a mais em todo PR de contrato, e o risco de ficarem fora de sincronia com o `openapi.json`.
- **CORS em desenvolvimento** em vez do proxy: o comportamento dos cookies e do CSRF seria diferente do de produção.
- **React Router em modo framework:** traz build e convenções próprias, sem ganho para uma SPA autenticada.
- **E2E contra o banco local:** misturaria os dados de teste com os de desenvolvimento.

## Consequências
- Um `pnpm install` na raiz instala tudo e já gera os tipos.
- Uma mudança no contrato que quebre o painel falha no `typecheck` do `fronts.yml`.
- O pacote principal tem cerca de 700 kB. A divisão por rota (`lazy` no roteador) entra quando a agenda real chegar.
