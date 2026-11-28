# 0010 — Trunk-based, Conventional Commits e GitHub Actions

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
Projeto de um desenvolvedor, com parte do trabalho feita com ajuda de agentes, em monorepo. As regras críticas (concorrência, crédito) precisam de testes rodando sempre.

## Decisão
- Trunk-based: branches curtas, PR com CI verde, squash merge, `main` protegida.
- Conventional Commits, com o tipo em inglês e a descrição em português; escopo = pasta ou módulo.
- GitHub Actions com workflows por pasta (`api`, `fronts`, `infra`, `deploy`), Renovate para dependências, OIDC para a AWS.

## Alternativas consideradas
- **Commits direto na main**: sem um ponto de revisão antes de integrar.
- **Git flow**: branches longas e cerimônia desnecessária para deploy contínuo.

## Consequências
- O repositório precisa ir para o GitHub (privado) antes do primeiro PR.
- O PR vira o lugar de revisão, inclusive do trabalho feito por agentes.

> **Nota (2026-11-28):** o deploy deixou de ser na AWS ([ADR-0014](0014-infra-vps-hostinger.md)): imagens no GHCR e deploy por SSH na VPS; não há OIDC. O restante desta decisão não muda.
