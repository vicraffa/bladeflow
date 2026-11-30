# 0022 — Status e cancelamento do agendamento: transições condicionais, evento do cancelamento e encaixe

**Status:** Aceito · **Data:** 2026-11-29

## Contexto
O ADR-0012 fixa que toda transição de estado é um `UPDATE` condicional. Este PR aplica isso ao agendamento (cancelar, concluir, não compareceu, job `NAO_ATUALIZADO`) e acrescenta o encaixe à criação (P13, P35). O cancelamento pela barbearia precisa avisar o cliente, mas o módulo de notificações ainda não existe.

## Decisão
- **`MudancasDoAgendamento`** concentra cancelamento e status:
  - lê o agendamento (autorização por objeto: o de outro cliente é 404), valida e faz `UPDATE ... WHERE id = ? AND status IN (<esperados>)`;
  - com 1 linha: auditoria na mesma transação e, no cancelamento pela barbearia, o evento;
  - com 0 linhas: relê (`EntityManager.refresh`). Se o status já é o pedido, é repetição e devolve o estado atual sem efeito; senão, 422 `STATUS_INVALIDO`;
  - concluir e não compareceu esperam `AGENDADO` **ou** `NAO_ATUALIZADO`, para a correção manual valer mesmo se o job virar o status no meio.
- **A repetição do cancelamento relê a decisão** (`devolveCredito`) da auditoria (`Auditoria.ultimoDepois`), para responder igual sem guardar mais uma coluna.
- **Evento `AgendamentoCanceladoPelaBarbearia(agendamentoId, clienteId)`** no pacote raiz do `agenda` (API pública), publicado na transação. Quando o módulo de notificações tiver um `@ApplicationModuleListener`, o registro de publicação do Spring Modulith (ADR-0007) garante a entrega depois do commit.
- **Job `MarcarNaoAtualizados`:** `UPDATE ... WHERE status = 'AGENDADO' AND fim <= agora − 1 h RETURNING id`, a cada 5 min, ShedLock, auditoria com `usuario_id` nulo.
- **Encaixe** no mesmo `CriarAgendamento`, com as mesmas travas e os mesmos `EXCLUDE`: o barbeiro só pode estar ocupado por agendamento ativo, nunca; jornada e bloqueio viram avisos que pedem confirmação; o funcionamento continua obrigatório.
- **Avisos no Problem Details:** `RegraNegocioException` aceita propriedades extras (ex.: `avisos`), escritas pelo `TratadorDeErros`.
- Sem travas de cliente e barbeiro no cancelamento e no status: essas mudanças só liberam horário, e o `UPDATE` condicional resolve a corrida.

## Alternativas consideradas
- **Gravar a notificação agora:** exigiria a tabela e a rota de notificações neste PR; o evento separa as duas coisas.
- **Coluna para "devolver mesmo assim":** dado só de auditoria; a assinatura vai gravar a devolução real em `credito_devolvido_em`.
- **`TRANSICAO_INVALIDA` 409:** o catálogo já tinha `STATUS_INVALIDO` 422 para transição não permitida.

## Consequências
- Cancelamentos pela barbearia feitos antes do PR das notificações não geram aviso (sem ouvinte, o evento não fica guardado).
- Testes obrigatórios: `CancelamentoIT`, `StatusDoAgendamentoIT` (com as corridas cancelar × concluir e job × correção) e `EncaixeIT`.
