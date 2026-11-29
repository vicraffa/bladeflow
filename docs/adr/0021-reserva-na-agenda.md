# 0021 — Reserva na agenda: travas, idempotência, catálogo do cadastro e "qualquer um"

**Status:** Aceito · **Data:** 2026-11-29

> Os números 0019 e 0020 ficam reservados para o painel (implementação e MVVM), em andamento em outra branch.

## Contexto
A reserva é a regra central do sistema: nenhuma sobreposição de agendamentos ativos por barbeiro nem por conta, nem parcial (CLAUDE.md, SPEC 6.2, ADR-0011). Ela depende de dados do cadastro (funcionamento, jornada, bloqueios, preços, clientes) e precisa aguentar o app repetir o envio depois de um timeout (ADR-0012).

## Decisão
- **Transação única**, nesta ordem:
  1. idempotência (trava da chave e procura);
  2. validações;
  3. `SELECT ... FOR UPDATE` no **cliente**;
  4. `FOR UPDATE` nos **barbeiros** em ordem crescente de id: só o escolhido, ou todos os candidatos no "qualquer um";
  5. remonta o dia **depois** das travas e confere janela, bloqueios e sobreposição do barbeiro e da conta;
  6. grava o agendamento, os itens com preço e duração, a auditoria e a chave.

  Os `EXCLUDE` da V2 são a garantia final, e o tradutor de restrições converte `ex_agendamento_barbeiro` e `ex_agendamento_cliente` nos mesmos 409.
- **Idempotência** (`compartilhado.Idempotencia`):
  - `pg_advisory_xact_lock` pela chave `(usuário, chave)`, para repetições simultâneas esperarem a primeira;
  - procura em `chave_idempotencia`: mesmo corpo → devolve o recurso relido; outro corpo → 422.
  - O hash é SHA-256 do corpo canônico, com o cliente e a origem já resolvidos.
  - A procura vem **antes** de antecedência e horizonte: uma repetição tardia devolve o já criado.
  - Um job diário apaga as chaves vencidas.
- **`CatalogoDaAgenda`:** a API pública do `cadastro` para a agenda, no pacote raiz do módulo.
  - Inclui unidade, funcionamento do dia com a exceção aplicada, serviços, barbeiros do dia (jornada, bloqueios, preços), clientes com nome e telefone, e as travas.
  - A agenda não lê tabelas do cadastro.
  - Os contatos vêm do `identidade` por `ContasDaEquipe.contatos` e `buscar`.
- **Cálculo de horários** (`agenda.dominio.Horarios`): uma função pura, testada sem banco.
  - A conta é feita em minutos do dia: o `LocalTime` dá a volta na meia-noite, e esse bug foi pego pelo `HorariosTest`.
- **"Qualquer um"** (`EscolhaDeBarbeiro`): menos `AGENDADO` no dia, com empate pelo `RandomGenerator` injetado (`SecureRandom` em produção, semente fixa nos testes).
- **Autorização por objeto** no caso de uso:
  - cliente só os próprios (o de outro é 404);
  - barbeiro só a própria agenda, sem telefone;
  - recepção vê tudo, com telefone.
- **Contrato:** a resposta de sucesso inferida e os erros em Problem Details valem também para as rotas novas (PR do contrato; regressão em `OpenApiExportIT`).

## Alternativas consideradas
- **Só o `EXCLUDE`, sem `FOR UPDATE`:** a corrida viraria erro de banco em vez de conflito explicado, e o "qualquer um" não conseguiria escolher outro barbeiro.
- **Travar só o barbeiro escolhido no "qualquer um":** dois pedidos simultâneos escolheriam o mesmo e um falharia, mesmo com outro barbeiro livre.
- **Guardar o corpo da resposta na chave de idempotência:** duplicaria dado pessoal (ADR-0012).

## Consequências
- O "qualquer um" trava todos os candidatos da unidade; com dezenas de barbeiros isso serializa reservas da mesma unidade. Para uma barbearia, é aceitável.
- Testes obrigatórios: `DisponibilidadeIT`, `CriarAgendamentoIT`, `ConcorrenciaDaAgendaIT`, `IdempotenciaDaAgendaIT`, `AutorizacaoDaAgendaIT`, `ClientesDaRecepcaoIT`, `HorariosTest` e `EscolhaDeBarbeiroTest`.
