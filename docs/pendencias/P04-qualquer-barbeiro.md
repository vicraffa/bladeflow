# P04 — Regra do "qualquer um"

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Decidido: o cliente pode escolher "qualquer barbeiro".

## Perguntas
1. Quando vários barbeiros estão livres no horário, qual fica com o cliente?
2. Como o preço é mostrado, se varia por barbeiro?
3. O cliente vê o nome do barbeiro antes de confirmar?

## Proposta
1. O que tiver menos atendimentos no dia (empate: sorteio). 2. "A partir de R$ X" na escolha e o valor exato na confirmação. 3. Sim.

## Decisão
Proposta aceita.
1. Entre os barbeiros livres que fazem todos os serviços, fica o que tiver menos atendimentos ativos no dia; empate por sorteio. A mesma regra escolhe o destino na redistribuição (P12, P14).
2. Na escolha, o app mostra "a partir de R$ X" (menor preço entre os barbeiros possíveis); na confirmação, o preço exato do barbeiro escolhido.
3. O cliente vê o nome do barbeiro antes de confirmar.
O agendamento fica com `sem_preferencia = true`.
