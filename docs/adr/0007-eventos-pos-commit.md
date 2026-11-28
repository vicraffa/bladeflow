# 0007 — Efeitos pós-commit por eventos com registro de publicação

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
Criar, cancelar e redistribuir agendamentos, assim como renovar assinaturas, gera notificações e push. Enviar o push dentro da transação atrasa a resposta e pode notificar algo que sofreu rollback.

## Decisão
- Os casos de uso publicam eventos de domínio (`AgendamentoCriado`, `BarbeiroDoAgendamentoAlterado`, ...).
- O módulo `notificacao` escuta com `@ApplicationModuleListener` (assíncrono, após o commit).
- O **registro de publicação de eventos do Spring Modulith** (tabela `event_publication`) guarda cada evento até o listener concluir; eventos incompletos são reprocessados quando a aplicação reinicia.
- Lembretes e avisos são idempotentes: `UNIQUE (usuario_id, tipo, referencia_id)` em `notificacao`.
- O que precisa estar na mesma transação (crédito, auditoria) **não** usa evento: é chamada direta.

## Alternativas consideradas
- **Chamada direta ao push dentro da transação**: acoplamento e notificação de algo que não aconteceu.
- **Fila externa (SQS)**: mais uma peça de infraestrutura sem necessidade no volume atual.

## Consequências
- Entrega ao menos uma vez; o listener precisa tolerar repetição (chave única).
- Nova tabela técnica `event_publication` na migration inicial; `notificacao` ganha `referencia_id`.

> **Nota (2026-11-28):** a unicidade de `notificacao` passou a ser a coluna `chave` (`UNIQUE`), e o push só é enviado se a notificação foi inserida ([ADR-0012](0012-idempotencia.md), itens 4 e 8). `referencia_id` continua como informação, sem `UNIQUE`.
