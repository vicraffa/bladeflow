# 0026 — Pagamento do atendimento: `CobrancaDoAgendamento`, porta `PagamentosDaAgenda` e trava do agendamento

**Status:** Aceito · **Data:** 2026-12-04

## Contexto
O `pagamento` registra, corrige e anula o pagamento do atendimento (SPEC 4.5, P15, P28, P39). Ele precisa do valor devido e do status do agendamento, e o desconto fica no agendamento. Já o `agenda` precisa saber se há pagamento válido: para mostrar a quitação e para recusar cancelar ou marcar falta em atendimento pago. A ARQUITETURA fixa `pagamento → agenda`.

## Decisão
- **`agenda.CobrancaDoAgendamento`** (API pública, pacote raiz): `travar(id)` faz `SELECT ... FOR UPDATE` no agendamento e devolve status, início, unidade, soma dos avulsos e desconto; `alterarDesconto(...)`; `consultar(id)` sem trava.
- **Porta `agenda.PagamentosDaAgenda`**, implementada pelo `pagamento` (`ValidosParaAgenda`): o pagamento válido de cada agendamento. Mesmo padrão dos ADR-0023, 0024 e 0025; a dependência continua `pagamento → agenda`.
- **Uma trava para tudo:** registrar pagamento, mudar desconto e corrigir ou anular travam primeiro o agendamento, depois o pagamento. Cancelar e marcar falta travam o mesmo agendamento antes de conferir a porta. Assim, um pagamento e um cancelamento simultâneos não deixam um atendimento cancelado e pago. O índice único parcial `uk_pagamento_agendamento_valido` é a garantia final (traduzido para 409 `PAGAMENTO_JA_REGISTRADO`).
- **Valor calculado pela API**, igual ao devido; a correção do desconto recalcula o valor na mesma transação.
- **Auditoria:** `PAGAMENTO_REGISTRADO`, `PAGAMENTO_CORRIGIDO` (antes, depois e motivo), `PAGAMENTO_ANULADO` e `DESCONTO_ALTERADO` (no agendamento), sem dado pessoal; o motivo vai em `auditoria.motivo`. Exceção decidida na revisão do PR #16: quando o motivo do desconto muda, o texto de antes e o de depois entram no snapshot. É texto livre, com a mesma orientação do motivo da correção (P28). O histórico (`GET /v1/agendamentos/{id}/pagamentos`) lê as correções da auditoria e os nomes por `identidade.ContasDaEquipe`.
- **Pendência "sem pagamento"** é paginada, com `aReceber` somado no banco, e fica no `agenda`, junto da "sem barbeiro". A consulta lê a tabela `pagamento` só para filtrar (`NOT EXISTS`), como o relatório; quem grava em `pagamento` continua sendo só o módulo `pagamento`.

## Alternativas consideradas
- **Valor digitado e conferido:** a SPEC fecha o valor no devido; digitar só abre espaço para erro.
- **Agenda chamando o `pagamento` direto:** criaria ciclo de dependência.
- **Coluna `quitado` no agendamento:** duas fontes da mesma verdade; o índice de pagamento válido já diz.
- **Anular o pagamento junto ao cancelar:** apagaria um registro de caixa sem que ninguém decidisse anulá-lo.

## Consequências
- `pagamento → identidade` (só `ContasDaEquipe.nomes`) entra nas dependências permitidas.
- Testes obrigatórios: `PagamentoDoAtendimentoIT` e `CorrecaoEAnulacaoDePagamentoIT`, com o registro disputado por duas atendentes.
- A anulação do pagamento do ciclo e a gorjeta sem valor devido ficam para quando forem pedidas (P39).
