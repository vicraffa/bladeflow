# 0031 — Revisão automática dos PRs com o Claude Code Action

**Status:** Aceito · **Data:** 2026-12-19

## Contexto
O PR é o lugar de revisão, inclusive do trabalho feito por agentes (ADR-0010), mas o projeto tem um único desenvolvedor e o ruleset pede 0 aprovações. Falta um segundo olhar automático em cada PR, que conheça as regras do `CLAUDE.md` e não tenha custo por uso.

## Decisão
- Workflow `.github/workflows/revisao.yml` com `anthropics/claude-code-action@v1`, disparado em `opened`, `synchronize`, `ready_for_review` e `reopened`.
- Roda o plugin oficial `code-review` com `--comment`: o Claude comenta cada problema na linha do diff, ou deixa um resumo quando não acha nada, em português do Brasil. Pula PRs em rascunho, fechados, triviais e os que ele já revisou.
- Autenticação pela assinatura do Claude do dono do projeto (`CLAUDE_CODE_OAUTH_TOKEN`, gerado com `claude setup-token`), em vez de chave da API.
- Não é check obrigatório do ruleset: a revisão comenta e o dono decide.

## Alternativas consideradas
- **Chave da API da Anthropic (`ANTHROPIC_API_KEY`)**: cobra por uso a cada PR.
- **CodeRabbit**: gratuito para repositório público, mas repositórios com menos de 10 estrelas podem precisar de disparo manual da revisão, e não lê o `CLAUDE.md` por padrão.
- **Code Review gerenciado do Claude**: sem arquivo de workflow, mas é para planos de equipe.

## Consequências
- Cada revisão consome o limite de uso da assinatura e minutos do GitHub Actions (gratuitos em repositório público).
- PRs de fork não recebem o segredo e ficam sem revisão.
- Se o token deixar de valer, a revisão falha até um novo segredo ser salvo.
