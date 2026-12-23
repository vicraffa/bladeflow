# Painel

Painel web da barbearia: React + Vite + shadcn/ui. Padrões em [`docs/padroes/frontend.md`](../docs/padroes/frontend.md), telas e menus em [`docs/painel-v1.md`](../docs/painel-v1.md), decisões nos ADRs [0019](../docs/adr/0019-painel-implementacao.md) e [0020](../docs/adr/0020-mvvm-nos-fronts.md).

## Pré-requisitos
- Node 24 (`.nvmrc`) com o corepack ligado (`corepack enable`), que traz o pnpm do `packageManager`.
- Para rodar com dados: a API no perfil `local` (ver [`api/README.md`](../api/README.md)). Para o E2E: Docker ligado.

## Comandos (na raiz do repositório)
| O quê | Comando |
|---|---|
| Instalar tudo (gera os tipos do `openapi.json`) | `pnpm install` |
| Rodar o painel em http://localhost:5173 | `pnpm --filter painel dev` |
| Lint, tipos, testes e build de todos os pacotes | `pnpm lint`, `pnpm typecheck`, `pnpm test`, `pnpm build` |
| Formatação | `pnpm format` (conferir: `pnpm format:check`) |
| E2E no navegador real | `pnpm --filter painel e2e` |

- O proxy do Vite manda `/v1` para `http://localhost:8080`, na mesma origem do painel, para os cookies e o CSRF funcionarem como em produção. Com a API em outra porta, use `BLADEFLOW_API_URL=http://localhost:8081`.
- A prévia dos componentes da agenda, do pagamento e das pendências fica em `/_previa`. Ela só existe em `vite dev`.
- O E2E sobe um PostgreSQL próprio (`e2e/compose.e2e.yaml`, porta 5433, dados em memória), a API na 8082 e o painel na 5180, e apaga o banco no fim. Ele nunca toca no banco do `compose.yaml`.
- No CI, o E2E roda no workflow `.github/workflows/e2e.yml` em todo PR que muda o painel, os pacotes ou a API.

## Estrutura
```
src/
├── app/            rotas, layout, providers
├── components/ui/  shadcn/ui
├── features/       <feature>/{model,viewmodels,views,paginas}/ + textos.ts
├── lib/            api, sessão (CSRF e renovação), erros
└── testes/         MSW e utilitários de teste
```
