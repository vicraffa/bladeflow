# P09 — Assinantes existentes na virada

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Decidido: não haverá cadastro retroativo. Mas no dia da virada existem assinantes no meio do ciclo, com parte do saldo já usada.

## Opções
- (a) Todos começam um ciclo novo na virada; a barbearia absorve os dias e créditos que já tinham.
- (b) Cada assinante entra no sistema na sua próxima renovação; até lá, segue no controle antigo.

## Perguntas
1. Qual opção?
2. Se (a), o pagamento desse primeiro ciclo é registrado como? (sem valor distorce o relatório; com valor gera receita falsa)

## Proposta
(b): não distorce relatório nem exige regra especial.

## Decisão
Opção (b): cada assinante entra no sistema na sua próxima renovação, como uma contratação normal (a `data_base` é a data dessa renovação). Até lá, segue no controle antigo, que a atendente consulta; se agendar pelo sistema nesse período, o agendamento é tratado como avulso e a atendente resolve no balcão conforme o controle antigo.
