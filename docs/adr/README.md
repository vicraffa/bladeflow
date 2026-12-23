# Registros de decisão de arquitetura (ADR)

Cada ADR registra uma decisão técnica: o contexto, o que foi decidido, as alternativas e as consequências. Regras de negócio ficam na SPEC e nas pendências; aqui fica o **como** e o **porquê** técnico.

- Numeração sequencial (`NNNN-titulo.md`). Um ADR aceito não é reescrito: se a decisão mudar, um novo ADR o **substitui**, e o antigo ganha o status "Substituído por ADR-NNNN".
- Status: Proposto, Aceito, Substituído.

| ADR | Decisão | Status |
|---|---|---|
| [0001](0001-monolito-modular.md) | Monólito modular por domínio com Spring Modulith | Aceito |
| [0002](0002-java-spring-maven.md) | Java 21 LTS, Spring Boot 4, Maven | Aceito |
| [0003](0003-mysql-e-invariantes-no-banco.md) | MySQL 8.4 LTS; invariantes garantidas no banco | Substituído por 0011 |
| [0004](0004-tempo-e-fuso.md) | Instantes em UTC, datas civis em São Paulo, `Clock` injetado | Aceito |
| [0005](0005-contrato-openapi.md) | OpenAPI gerado pela API e cliente TypeScript gerado | Aceito |
| [0006](0006-autenticacao.md) | Autenticação própria: JWT curto + token de renovação no banco | Substituído por 0013 |
| [0007](0007-eventos-pos-commit.md) | Efeitos pós-commit por eventos com registro de publicação | Aceito |
| [0008](0008-frontends-e-monorepo.md) | Painel React + Vite + shadcn/ui; app Expo Router; monorepo pnpm | Aceito |
| [0009](0009-infra-aws-opentofu.md) | AWS sa-east-1 com OpenTofu; ECS Fargate sem NAT | Substituído por 0014 |
| [0010](0010-git-e-ci.md) | Trunk-based, Conventional Commits, GitHub Actions | Aceito |
| [0011](0011-postgresql-e-invariantes-no-banco.md) | PostgreSQL; restrições de exclusão e índices únicos parciais | Aceito |
| [0012](0012-idempotencia.md) | Idempotência: `UPDATE` condicional, `Idempotency-Key` na criação, chave única de notificação | Aceito |
| [0013](0013-autenticacao.md) | Autenticação própria com refresh em voo único e janela de tolerância | Aceito |
| [0014](0014-infra-vps-hostinger.md) | VPS Hostinger em São Paulo com Docker Compose; backup pgBackRest no S3 sa-east-1 | Aceito |
| [0015](0015-sessao-implementacao.md) | Sessão: cookies do painel, CSRF, chave JWT por perfil e primeiro ADMIN por variáveis (detalha o 0013) | Aceito; leitura do token substituída por 0029 |
| [0016](0016-limites-de-tentativa.md) | Limites de tentativa com Bucket4j sobre PostgreSQL (login, depois SMS) e na borda (Caddy) | Aceito |
| [0017](0017-cadastro-e-codigo-sms.md) | Cadastro, código SMS (HMAC, uso único) e recuperação; canal de verificação e limites de envio | Aceito |
| [0018](0018-modulo-cadastro.md) | Módulo cadastro: dependência da identidade, listas gravadas por inteiro, tradutor de restrições e operações diretas até a agenda | Aceito |
| [0019](0019-painel-implementacao.md) | Painel: workspaces pnpm, versões, tipos gerados no build, proxy do Vite, sessão com `navigator.locks` e E2E com Playwright num banco próprio | Aceito |
| [0020](0020-mvvm-nos-fronts.md) | MVVM leve com hooks nos fronts, com barreira no ESLint para a View não chamar a API | Aceito |
| [0021](0021-reserva-na-agenda.md) | Reserva na agenda: travas cliente → barbeiros, idempotência, CatalogoDaAgenda e "qualquer um" | Aceito |
| [0022](0022-status-e-cancelamento.md) | Status e cancelamento: transições condicionais, evento do cancelamento pela barbearia, job NAO_ATUALIZADO e encaixe | Aceito |
| [0023](0023-agenda-futura.md) | Agenda futura nas mudanças de barbeiro: porta `AgendaFutura` no cadastro, travas unidade → barbeiros, redistribuição e sem barbeiro | Aceito |
| [0024](0024-assinaturas.md) | Assinaturas: porta `PagamentoDoCiclo`, datas a partir da data base, encerramento sem o job | Aceito |
| [0025](0025-credito-na-agenda.md) | Crédito na agenda: `CreditosDaAgenda`, reserva e devolução condicionais, porta `UsoDosSaldos` | Aceito |
| [0026](0026-pagamento-do-atendimento.md) | Pagamento do atendimento: `CobrancaDoAgendamento`, porta `PagamentosDaAgenda`, trava do agendamento | Aceito |
| [0027](0027-lista-e-ficha-do-cliente.md) | Lista e ficha do cliente: leitura no `relatorio`, histórico na `agenda`, ciclos e pagamento no `assinatura` | Aceito |
| [0028](0028-relatorios-e-csv.md) | Relatórios de caixa, produção e assinaturas, com CSV gerado pela API | Aceito |
| [0029](0029-csrf-do-painel.md) | CSRF do painel: o cookie de acesso vira Bearer depois do filtro de CSRF (substitui em parte o 0015) | Aceito |
| [0030](0030-equipe.md) | Equipe: perfis por SQL condicional e trava dos ADMIN | Aceito |
| [0031](0031-revisao-automatica.md) | Revisão geral automática dos PRs com o Claude Code Action e a assinatura do Claude, junto com o Codex | Aceito |
| [0032](0032-pasta-shared-e-index-das-telas.md) | Painel: pasta `shared/` para o genérico, `index.ts` público por tela e barreira no ESLint entre telas | Aceito |
| [0033](0033-app-implementacao.md) | App do cliente: base no monorepo, sessão por token no SecureStore, rotas protegidas por sessão e testes com Jest e MSW | Aceito |

## Modelo

```
# NNNN — Título

**Status:** Proposto | Aceito | Substituído por ADR-NNNN · **Data:** AAAA-MM-DD

## Contexto
## Decisão
## Alternativas consideradas
## Consequências
```
