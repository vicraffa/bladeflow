# 0012 — Idempotência das operações

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
Clique duplo, novo envio após timeout, job concorrendo com ação manual e reprocessamento de eventos podem repetir uma operação. A revisão de 28/11 levantou 8 riscos; todos foram aprovados com as correções abaixo.

## Decisão

### Princípio
Toda transição de estado é um `UPDATE ... WHERE id = ? AND status = <esperado>`. Se 1 linha mudou, os efeitos colaterais (crédito, auditoria, evento) acontecem. Se 0 linhas mudaram, o caso de uso relê a linha:
- já está no estado de destino → responde **200 com o estado atual**, sem efeito e sem auditoria;
- está em outro estado → `STATUS_INVALIDO` (422).

### Os 8 casos
1. **Cancelamento** de agendamento: `UPDATE agendamento SET status = 'CANCELADO', ... WHERE id = ? AND status IN ('AGENDADO', 'NAO_ATUALIZADO')`. O crédito só é devolvido e a auditoria só é gravada se 1 linha mudar. Cancelar de novo devolve 200.
2. **Renovação**: o corpo traz o `numeroCiclo` que o ADMIN espera criar. Se esse ciclo já existe → 200 com ele. Se não é o próximo → 409 `CICLO_DIVERGENTE`. O `UNIQUE (assinatura_id, numero)` e a exclusão de intervalo do ciclo ([ADR-0011](0011-postgresql-e-invariantes-no-banco.md)) são a garantia final.
3. **Refresh em paralelo**: ver [ADR-0013](0013-autenticacao.md).
4. **Notificação**: `notificacao.chave` com `UNIQUE`, no lugar de `UNIQUE (usuario_id, tipo, referencia_id)`, que suprimia avisos legítimos (ex.: o mesmo agendamento redistribuído duas vezes). A chave é:
   - lembrete: `lembrete:<agendamentoId>:<inicio em epoch s>`; se o horário mudar, gera um lembrete novo;
   - vencimento: `vencimento-7d:<cicloId>` e `vencimento-0d:<cicloId>`;
   - demais avisos: `<tipo>:<eventoId>`, em que todo evento de domínio carrega um `UUID eventoId` criado ao publicar.
5. **Novo envio após timeout**: header opcional `Idempotency-Key` (UUID) em `POST /v1/agendamentos`, `POST /v1/agendamentos/{id}/pagamentos`, `POST /v1/assinaturas` e `POST /v1/assinaturas/{id}/renovacao`.
   - Tabela `chave_idempotencia`: id, usuario_id, chave, operacao, hash_corpo (SHA-256), recurso_id, criado_em, expira_em (24 h); `UNIQUE (usuario_id, chave)`.
   - O registro é inserido **na mesma transação** do caso de uso. Uma repetição concorrente espera no índice único e, depois do commit da primeira, cai no conflito.
   - Repetição com o mesmo corpo → mesmo status (201) e o recurso **relido pelo `recurso_id`**: não guardamos o corpo da resposta, para não duplicar dado pessoal.
   - Mesma chave com outro corpo → 422 `CHAVE_IDEMPOTENCIA_REUTILIZADA`.
   - Se a primeira tentativa falhou (rollback), a chave não existe e a repetição executa de novo.
   - Um job diário apaga as chaves expiradas.
6. **Job contra ação manual**: os jobs usam o mesmo `UPDATE` condicional, com a condição completa na própria instrução. Exemplos: `NAO_ATUALIZADO` só `WHERE status = 'AGENDADO' AND fim < :limite`; a expiração só `WHERE status = 'ATIVA'` e sem ciclo que cubra hoje. 0 linhas = já tratado por outra pessoa; o job segue adiante. A renovação trava a assinatura com `FOR UPDATE`, e o job de expiração usa a mesma ordem de locks.
7. **Prévia de realocação desatualizada**: a confirmação traz `idsPrevia` (os agendamentos que o admin viu). A transação recalcula a lista depois dos locks; se ela divergir, responde 422 `CONFIRMACAO_NECESSARIA` com a lista nova, sem aplicar nada (o mesmo código já usado pelo encaixe).
8. **Push duplicado**: o listener faz `INSERT ... ON CONFLICT (chave) DO NOTHING` em `notificacao` e só envia o push se 1 linha entrou. Uma repetição do evento não reenvia.

## Alternativas consideradas
- **`Idempotency-Key` em todas as rotas de escrita**: as transições já são idempotentes pelo princípio acima; a chave só é necessária onde o `POST` cria recurso.
- **`Idempotency-Key` obrigatório**: quebraria chamadas manuais e testes, sem ganho real para os nossos dois fronts, que sempre enviam a chave.
- **Guardar o corpo da resposta na chave**: duplica dado pessoal e envelhece; reler o recurso é mais simples.
- **Lock otimista (`@Version`)**: troca a repetição silenciosa por erro e não cobre o job.

## Consequências
- O push passa a ser entregue no máximo uma vez: se o envio falhar depois do `INSERT`, o aviso continua na área de notificações do app, mas o push não é reenviado.
- O lote dos jobs não aborta por linha já tratada.
- Testes obrigatórios novos em [`padroes/testes.md`](../padroes/testes.md).
- A remoção anterior do `Idempotency-Key` fica revertida.
