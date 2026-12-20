# P41 — Número de unidades: múltiplas, não só duas

**Status:** Decidido (20/12/2026) · **Bloqueia o banco:** Não (sem migration)

## Contexto
A SPEC, o `CLAUDE.md` e o README descreviam "uma barbearia com duas unidades", e algumas regras eram escritas para duas ("nunca nas duas", "depois a outra"). O código não tem esse limite:
- a tabela `unidade` não tem teto, e agendamentos, horários, exceções, barbeiros, pagamentos e assinaturas apontam para ela por chave estrangeira;
- o cadastro de unidades cria, inativa e reativa quantas forem precisas;
- o painel lista todas no seletor do topo, com "Todas as unidades"; a agenda pede a escolha quando há mais de uma, e pendências e relatórios filtram por unidade ou somam todas.

## Decisão
A barbearia pode ter **múltiplas unidades**. Nenhuma regra muda: o texto passa a valer para qualquer número.
- SPEC 1: "uma barbearia com múltiplas unidades".
- SPEC 4.1 (P14): o barbeiro fica em uma única unidade por vez, "nunca em mais de uma".
- SPEC 10 (P24): piloto em uma unidade, "depois as demais".
- Continua sendo **uma barbearia só**: várias barbearias com dados separados no mesmo sistema (multi-tenant) não fazem parte do escopo.

## O que não muda
- Os critérios de aceite (P25) e os números de infraestrutura (P23) continuam medidos com as duas unidades do cenário de referência.
- Os ADRs 0001 e 0014 citam "duas unidades" no contexto em que foram aceitos. Pela regra do projeto, ADR aceito não é reescrito, e a decisão técnica deles não depende do número de unidades.

Refletido na SPEC 1, 4.1 e 10 (v1.33), no `CLAUDE.md` e no README.
