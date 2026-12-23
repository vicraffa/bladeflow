# Git, revisão e CI

## Fluxo
- **Trunk-based**: a `main` está sempre pronta para deploy. Trabalho em branches curtas (de horas a poucos dias) criadas a partir da `main`.
- Nome da branch: `<tipo>/<descricao-curta>` (`feat/criar-agendamento`, `fix/ciclo-fim-de-mes`, `docs/adr-tempo`).
- Integração só por **Pull Request** com o CI verde. Merge por *squash*; a mensagem do squash segue o padrão abaixo.
- Proteção da `main`: sem push direto, CI obrigatório, histórico linear.
- Commit só quando o dono do projeto pedir (regra do `CLAUDE.md`).

## Configuração do repositório
- **Identidade:** commits com a identidade Git do dono do projeto, sem linha `Co-Authored-By`.
- **Início:** os dois primeiros commits (configuração e documentação) foram direto na `main`, que estava vazia. A partir daí, vale o fluxo de branch e PR acima. A proteção da `main` é configurada no GitHub depois do push inicial.
- **`.gitattributes`:**
  - `* text=auto eol=lf`: todo texto em LF, porque CI e VPS são Linux e scripts shell, `mvnw` e Docker quebram com CRLF;
  - `*.bat`, `*.cmd` e `*.ps1` em CRLF, porque rodam no Windows (`mvnw.cmd`);
  - imagens, `*.jar` e `*.woff2` como binários.
- **`.gitignore` ignora:**
  - arquivos de sistema e de editor (com exceção do `.vscode/extensions.json`);
  - `.env`, `.env.*` e `*.pem`, com exceção do `.env.exemplo`, que só lista os nomes das variáveis;
  - `.claude/settings.local.json`;
  - `target/`, `node_modules/`, `dist/`, `.expo/`, `coverage/` e `*.tsbuildinfo`;
  - `.terraform/`, `*.tfstate*` e `crash.log`;
  - `*.log`.
- **Ruleset `proteger-main` (GitHub → Settings → Rules):**
  - ativo, sem bypass, alvo na `main`;
  - restringe exclusão, exige histórico linear e PR (0 aprovações enquanto houver um único desenvolvedor, conversas resolvidas, só squash) e bloqueia force push;
  - sem assinatura obrigatória de commits por enquanto;
  - **status checks obrigatórios (ativo desde 28/11/2026):** os jobs `api`, `fronts` e `e2e` (este desde 22/12/2026), com origem GitHub Actions e "Require branches to be up to date before merging". Quando a `main` anda, o PR precisa de "Update branch" e de um CI verde de novo antes do merge;
  - workflow novo com check obrigatório (`infra`): segue o padrão abaixo e só entra no ruleset depois de rodar uma vez num PR.
- **Repositório:** só squash merge, com o título do PR como mensagem (Conventional Commits); branches apagadas depois do merge.
- **Check obrigatório sempre presente:** um workflow cujo job é check obrigatório **não usa `paths` no gatilho**. Se usasse, um PR que não toca a pasta nunca receberia o status e ficaria bloqueado. A detecção de mudança acontece dentro do job (`git diff` contra a base), e os passos pesados só rodam quando a pasta mudou. Exemplo: `.github/workflows/api.yml`.
- **Versionados de propósito:**
  - `terraform.tfvars` de cada ambiente, sem segredos;
  - `.terraform.lock.hcl`;
  - `pacotes/api-client/openapi.json`;
  - `pnpm-lock.yaml` e `.mvn/wrapper/`.

## Mensagens (Conventional Commits)
`<tipo>(<escopo>): <descrição no imperativo, em português>`

- Tipos: `feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `build`, `ci`, `perf`.
- Escopo = pasta ou módulo: `api`, `api/agenda`, `painel`, `app`, `infra`, `docs`, `api-client`.
- Exemplos: `feat(api/agenda): cria agendamento com lock por barbeiro`, `fix(api/assinatura): fim do ciclo em meses sem o dia 31`, `docs: adiciona ADR de tempo e fuso`.
- Mudança incompatível de contrato: `!` após o escopo e rodapé `BREAKING CHANGE:`.

## Pull Request
- Pequeno e com um objetivo. Descrição: o quê, por quê, como testar, e a referência à SPEC (`SPEC 4.3`) ou à ADR.
- Checklist: testes obrigatórios da área ([testes.md](testes.md)), migration nova (nunca editada), `openapi.json` atualizado se o contrato mudou, SPEC/ADR atualizadas se uma decisão mudou.

## CI (GitHub Actions)
Um workflow por área. Os que são check obrigatório rodam em todo PR e decidem dentro do job se os passos pesados rodam (ver "Check obrigatório sempre presente"); os demais podem filtrar por `paths` no gatilho:

| Workflow | Quando | Passos |
|---|---|---|
| `api.yml` | todo PR e push na `main` (o `verify` só roda se mudar `api/**`, `compose.yaml`, `pacotes/api-client/**` ou o próprio workflow) | `./mvnw verify` (Spotless, testes com Testcontainers, Modulith/ArchUnit); exporta o OpenAPI e falha se diferir de `pacotes/api-client/openapi.json` |
| `fronts.yml` | todo PR e push na `main` (os passos só rodam se mudar `painel/**`, `app/**`, `pacotes/**`, os arquivos do pnpm, `.nvmrc`, `.prettierignore` ou o próprio workflow) | `pnpm install --frozen-lockfile`, `format:check`, `lint`, `typecheck`, `test`, `build` (no app, o `build` é o `expo export --platform web`). O E2E do painel fica no `e2e.yml` |
| `e2e.yml` | todo PR e push na `main` (os passos só rodam se mudar `painel/**`, `pacotes/**`, `api/**`, `compose.yaml`, os arquivos do pnpm, `.nvmrc` ou o próprio workflow) | Compila a API, instala as dependências e o Chromium e roda `pnpm --filter painel e2e` (PostgreSQL próprio na 5433, API na 8082, painel na 5180; ADR-0019). Na falha, guarda `painel/test-results/` como artefato por 7 dias. Check obrigatório desde 22/12/2026 |
| `revisao.yml` | todo PR aberto, atualizado, reaberto ou marcado como pronto | Revisão geral do Claude (`claude-code-action`) num comentário em português a cada execução, que complementa os apontamentos de linha do Codex; pula fork e rascunho; não é check obrigatório ([ADR-0031](../adr/0031-revisao-automatica.md)) |
| `infra.yml` | `infra/**` | `tofu fmt -check`, `tofu validate`, `tflint`; `tofu plan` comentado no PR |
| `deploy.yml` | push na `main` | Imagem da API → GHCR (tag = SHA); SSH na VPS como `deploy` → `docker compose pull api && docker compose up -d`, espera o readiness e volta para a imagem anterior se falhar; painel construído e copiado (`rsync`) para o volume do Caddy; `tofu apply` só manual (`workflow_dispatch`) |

- Segredos do GitHub: chave SSH do usuário `deploy` (só para deploy, com `known_hosts` fixado), token da API da Hostinger e chave AWS do OpenTofu, estes dois usados só no `infra.yml`/`tofu apply`. Nenhum segredo da aplicação passa pelo CI: eles ficam no `.env` da VPS ([ADR-0014](../adr/0014-infra-vps-hostinger.md)).
- `CLAUDE_CODE_OAUTH_TOKEN`: usado só no `revisao.yml` ([ADR-0031](../adr/0031-revisao-automatica.md)). Gerado pelo dono do projeto com `claude setup-token` e salvo em Settings → Secrets and variables → Actions. Dá acesso à assinatura do Claude: nunca vai para o código, um `.env`, um comentário ou um log. Expira: quando a revisão começar a falhar por autenticação, gerar outro e substituir o segredo. Se vazar, revogar o token e gerar um novo.
- Dependências atualizadas pelo Renovate (agrupadas por ecossistema, semanalmente).
- Builds do app (EAS) disparados manualmente; OTA só pelo dev (P22).

## Versões
- API: imagem marcada com o SHA do commit; `/actuator/info` mostra a versão.
- App: versão semântica no `app.json`; `versao-minima` atualizada na API quando uma versão antiga deixa de funcionar.
