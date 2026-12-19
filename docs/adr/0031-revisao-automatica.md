# 0031 — Revisão geral automática dos PRs com o Claude Code Action

**Status:** Aceito · **Data:** 2026-12-19

## Contexto
O PR é o lugar de revisão, inclusive do trabalho feito por agentes (ADR-0010), mas o projeto tem um único desenvolvedor e o ruleset pede 0 aprovações. O Codex já revisa cada PR, mas comenta só problemas pontuais na linha do diff. Falta uma revisão do PR como um todo, que conheça as regras do `CLAUDE.md` e não tenha custo por uso.

## Decisão
- Workflow `.github/workflows/revisao.yml` com `anthropics/claude-code-action@v1`, disparado em `opened`, `synchronize`, `ready_for_review` e `reopened`.
- O Claude deixa um único comentário de revisão geral, em português do Brasil, atualizado a cada push (`track_progress`): resumo, alinhamento com o `CLAUDE.md`, a SPEC e os ADRs, impacto e riscos, testes, checklist do PR e veredito. Não repete os apontamentos de linha do Codex.
- Pula PRs de fork (não recebem o segredo) e rascunhos.
- Autenticação pela assinatura do Claude do dono do projeto (`CLAUDE_CODE_OAUTH_TOKEN`, gerado com `claude setup-token`), em vez de chave da API.
- Não é check obrigatório do ruleset: a revisão comenta e o dono decide.

## Alternativas consideradas
- **Chave da API da Anthropic (`ANTHROPIC_API_KEY`)**: cobra por uso a cada PR.
- **CodeRabbit**: gratuito para repositório público, mas repositórios com menos de 10 estrelas podem precisar de disparo manual da revisão.
- **Code Review gerenciado do Claude**: sem arquivo de workflow, mas é para planos de equipe.
- **Plugin `code-review` com comentários na linha**: repetiria o tipo de apontamento que o Codex já faz.

## Consequências
- Cada revisão consome o limite de uso da assinatura e minutos do GitHub Actions (gratuitos em repositório público).
- PRs de fork ficam sem a revisão do Claude; o Codex continua revisando.
- Se o token deixar de valer, a revisão falha até um novo segredo ser salvo.
