# P05 — Campo "para quem" no agendamento

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não mais

## Contexto
Havia sido decidido que uma conta poderia ter agendamentos no mesmo horário com profissionais diferentes (ex.: pai e filho).

## Perguntas
1. Adicionar um campo opcional de texto "para quem" no agendamento?
2. A assinatura do titular pode ser usada para o atendimento de outra pessoa?

## Proposta
1. Sim, nome livre e opcional, sem outros dados (evita tratar dados de menores). 2. Não: assinatura é pessoal e intransferível.

## Decisão
1. **Não.** Não é possível agendar para outra pessoa além do cliente da conta, e não existe o campo "para quem". Se, no dia, o cliente mandar outra pessoa (filho ou qualquer um) no lugar dele, o agendamento continua sendo tratado como dele: status, crédito de assinatura e histórico.
2. **Não.** A assinatura só pode ser usada pelo titular.

## Adiado (próximo passo): agendamentos simultâneos da mesma conta
A regra antiga ("mesma conta, mesmo horário, profissionais diferentes") existia para o caso pai e filho. Com a decisão 1, dois agendamentos simultâneos da mesma conta só fazem sentido se forem para outra pessoa, o que deixou de ser permitido.

**Decisão (28/11/2026):** permitir simultâneos fica para depois do MVP (SPEC, seção 11). **Confirmado pelo cliente:** no MVP, uma conta não pode ter agendamentos sobrepostos (validado no backend, com `FOR UPDATE` também na linha do cliente); não muda o modelo de dados.
