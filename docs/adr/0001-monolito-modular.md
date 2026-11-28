# 0001 — Monólito modular por domínio

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
Um backend atende o painel e o app de uma barbearia com duas unidades, mantido por um desenvolvedor. As regras mais críticas (agendamento + reserva de crédito + auditoria) precisam acontecer na mesma transação.

## Decisão
Um único deploy Spring Boot, organizado em módulos de negócio (`identidade`, `cadastro`, `agenda`, `assinatura`, `pagamento`, `notificacao`, `relatorio`, `privacidade`, `compartilhado`). Cada módulo expõe uma API pública mínima no pacote raiz e esconde o resto em subpacotes (`api`, `aplicacao`, `dominio`, `infra`). O Spring Modulith verifica as fronteiras em teste. As entidades JPA são o modelo de domínio (sem modelo paralelo).

## Alternativas consideradas
- **Microsserviços**: exigiriam transação distribuída para algo que é uma transação local; custo operacional injustificável.
- **Hexagonal completa** (domínio sem JPA, portas e adaptadores em tudo): isolamento máximo, mas duplica cada entidade e cada mapeamento, um ganho que este sistema não usa.
- **Camadas globais** (controller/service/repository): simples no início, mas as regras de agenda, crédito e pagamento se misturam.

## Consequências
- Chamadas entre módulos na mesma transação são simples e seguras.
- Um módulo pode virar um serviço separado no futuro, se precisar, porque as fronteiras já existem.
- Exige disciplina nas dependências (sem ciclos); o teste `verify()` quebra o build se alguém violar.
