# 0031 — Revisão geral automática dos PRs com o Claude Code Action

**Status:** Aceito · **Data:** 2026-12-19

## Contexto
O PR é o lugar de revisão, inclusive do trabalho feito por agentes (ADR-0010), mas o projeto tem um único desenvolvedor e o ruleset pede 0 aprovações. O Codex já revisa cada PR, mas comenta só problemas pontuais na linha do diff. Falta uma revisão do PR como um todo, que conheça as regras do `CLAUDE.md` e não tenha custo por uso.

## Decisão
- Workflow `.github/workflows/revisao.yml` com `anthropics/claude-code-action@v1`, disparado em `opened`, `synchronize`, `ready_for_review` e `reopened`.
- A cada execução, o Claude publica com `gh pr comment` um comentário de revisão geral, em português do Brasil: resumo, alinhamento com o `CLAUDE.md`, a SPEC e os ADRs, impacto e riscos, testes, checklist do PR e veredito. Não repete os apontamentos de linha do Codex. Cada push gera uma revisão nova, e o histórico fica no PR; o `track_progress` mostra no PR que a revisão está rodando.
- O Claude só lê: as ferramentas liberadas são `gh pr diff`, `gh pr view` e `gh pr comment`, além da leitura dos arquivos do checkout. O workflow tem `pull-requests: write` só para publicar o comentário.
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
- Um push durante uma revisão cancela a execução em andamento (`cancel-in-progress`); o comentário de progresso dela pode ficar parado em "em andamento", e a revisão do push novo sai num comentário próprio.
- O `CLAUDE.md` e a pasta `.claude/` usados na revisão são os da branch base, não os do PR: um PR que muda o `CLAUDE.md` é revisado pelas regras que valem na `main`.
- PRs abertos por bots são recusados pela ação, que por padrão não aceita bots, e o job falha. Hoje nenhum bot abre PR aqui; quando o Renovate for configurado, decidir entre pular bots no `if` do job ou liberá-lo em `allowed_bots`.
