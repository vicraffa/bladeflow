# 0023 — Agenda futura nas mudanças de barbeiro: porta no cadastro, travas e redistribuição

**Status:** Aceito · **Data:** 2026-11-29

> Detalha o ADR-0018 ("obrigatório no PR da agenda") e a ARQUITETURA 3 e 5 (o `agenda` orquestra as mudanças de cadastro que afetam a agenda).

## Contexto
Realocação, inativação, bloqueio e jornada são rotas do `cadastro`, mas precisam, na mesma transação, da prévia e da redistribuição dos agendamentos futuros, que são do `agenda`. O `agenda` já depende do `cadastro` (ADR-0021); o contrário criaria um ciclo.

## Decisão
- **Porta `cadastro.AgendaFutura`** (pacote raiz, API pública do `cadastro`), implementada por `agenda.AgendaFuturaDoBarbeiro`. As rotas e as respostas continuam no `cadastro`, iguais; o controller passa a mudança do cadastro como um `Supplier` e o `agenda` a executa dentro da transação dele. A dependência continua só `agenda → cadastro`; quem orquestra é o `agenda`, como pede a ARQUITETURA.
- **Ordem das travas:** unidade de destino (só na realocação) → todos os barbeiros ativos da unidade de origem e o próprio, em id crescente. É a ordem do cadastro (unidade → barbeiro). As reservas travam cliente → barbeiros e nunca a unidade, então não há ciclo de espera; a redistribuição não muda o cliente e não trava a linha dele.
- **Afetados recalculados depois das travas** e comparados com os `idsPrevia`; diferença → 422 `CONFIRMACAO_NECESSARIA` com `afetados`, nada aplicado.
- **Redistribuição** (`DestinoNaUnidade` + `EscolhaDeBarbeiro`): candidatos da unidade original que fazem todos os serviços (preço do cadastro só para saber quem faz; o preço gravado não muda), livres com a duração gravada, sem a antecedência de 1 h; o barbeiro de origem nunca é destino. `UPDATE ... WHERE barbeiro_id = :origem AND status = 'AGENDADO'`.
- **Releitura:** a mudança do cadastro limpa o contexto de persistência (`@Modifying(clearAutomatically = true)`), então cada afetado é relido pelo id antes de redistribuir; depois de cada `UPDATE`, o agendamento é relido para o próximo afetado ver o dia certo.
- **Evento `BarbeiroDoAgendamentoAlterado(agendamentoId, clienteId)`** na redistribuição e na atribuição; o aviso ao cliente vem com o módulo de notificações (como no ADR-0022, sem ouvinte o evento não fica guardado).
- **Sem barbeiro:** `SemBarbeiro` lista (com barbeiro anterior e motivo lidos da auditoria), mostra as opções e atribui com trava do barbeiro e `UPDATE ... WHERE barbeiro_id IS NULL`.

## Alternativas consideradas
- **Mover as quatro rotas para um controller do `agenda`:** as respostas usam os tipos do `cadastro`, e o contrato mudaria de nome sem necessidade.
- **Evento do cadastro e redistribuição depois do commit:** a mudança e a redistribuição precisam ser atômicas (a prévia confirmada vale para as duas).
- **Travar só o barbeiro de origem e o escolhido:** duas redistribuições simultâneas poderiam escolher o mesmo destino.

## Consequências
- A realocação de um barbeiro serializa as reservas dos barbeiros da unidade de origem enquanto dura; para uma barbearia, é aceitável.
- Testes obrigatórios: `RedistribuicaoIT` e `SemBarbeiroIT` (com a corrida realocação × reserva).
