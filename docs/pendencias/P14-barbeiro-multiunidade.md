# P14 — Barbeiro em mais de uma unidade

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim

## Contexto
A proposta original era gravar a unidade em cada linha de jornada, para o barbeiro poder atender nas duas unidades.

## Resposta do cliente
- Nenhum barbeiro trabalha nas duas unidades, nem de forma fixa nem eventual: ele é alocado em uma ou na outra.
- Pode deixar de trabalhar em uma para trabalhar só na outra.
- Não há transferência com data programada: o admin simplesmente aloca ou realoca.
- Ao realocar com agendamentos pendentes, o painel avisa o admin; se ele confirmar, os agendamentos pendentes do barbeiro passam a "sem preferência".

## Decisão (28/11/2026)
- `barbeiro.unidade_id` guarda a unidade atual. A jornada não tem unidade.
- Uma versão anterior desta decisão usava a tabela `alocacao_barbeiro` (com início e fim) para programar transferências; foi descartada por não ser necessária. O histórico de unidades fica em `auditoria`.
- Fluxo de realocação:
  1. O admin escolhe a nova unidade.
  2. O backend devolve os agendamentos pendentes do barbeiro (`AGENDADO`, início no futuro). O painel mostra o aviso com a lista.
  3. Sem pendentes: confirma direto. Com pendentes: o admin confirma ciente.
  4. Na mesma transação, com `FOR UPDATE` no barbeiro: muda `unidade_id`, coloca os pendentes como "sem preferência" (mantendo a unidade original do agendamento) e registra tudo em `auditoria`.

## O que "sem preferência" faz com o horário

**Decidido (28/11/2026):** opção (a), redistribuição automática, com (b) como recurso para o que não couber. O cliente é notificado da troca. O preço gravado se mantém. Detalhes na SPEC 4.1. A escolha do barbeiro de destino usa a regra do "qualquer um" (P04) (decidida: menos atendimentos no dia, empate por sorteio).

### Opções consideradas
Hoje todo agendamento tem um barbeiro, e é essa linha que impede a dupla reserva. Ao tirar o barbeiro, é preciso escolher:

- **(a) Redistribuir automaticamente:** cada pendente vai para outro barbeiro da unidade que esteja livre no horário e faça os serviços, pela mesma regra do "qualquer um" (P04). O agendamento fica marcado como "sem preferência" e o cliente é notificado da troca. Os que não couberem em ninguém ficam sem barbeiro (ver b). **Proposta.**
- **(b) Ficar sem barbeiro:** o agendamento continua marcado, sem barbeiro, e aparece na lista de pendências do painel para a recepção atribuir ou cancelar (cancelamento pela barbearia: devolve crédito e notifica). Enquanto isso, o horário não está reservado para ninguém e pode lotar. **Usada só quando (a) não encontra barbeiro.**

Consequências no modelo: `agendamento.barbeiro_id` passa a aceitar nulo (só nesse caso) e entra `agendamento.sem_preferencia`. O preço gravado no agendamento não muda, mesmo que o novo barbeiro cobre outro valor (proposta).

