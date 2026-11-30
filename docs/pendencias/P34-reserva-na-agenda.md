# P34 — Reserva na agenda: detalhes que a SPEC não fixava

**Status:** Decidido (29/11/2026) · **Bloqueia o banco:** Não (V5 só liga a extensão `unaccent`)

## Contexto
O primeiro PR da agenda (reserva: disponibilidade, criação avulsa, "qualquer um", clientes da recepção) precisou de regras que a SPEC 4.1 e a P04 deixavam em aberto.

## Decisão
1. **Agenda em 3 PRs:**
   1. reserva;
   2. cancelamento, status, job `NAO_ATUALIZADO` e encaixe;
   3. prévia e redistribuição das mudanças de cadastro com agenda futura (P12, P14, ADR-0018).

   Os créditos de assinatura entram depois do módulo `assinatura`. Até lá, todo agendamento é avulso.
2. **Janela do dia** = funcionamento da unidade ∩ jornada do barbeiro.
   - A exceção da data substitui a semana; sem horários, a unidade está fechada.
   - O atendimento inteiro (soma das durações) cabe num único intervalo da janela.
3. **Antecedência de 1 h também no painel**, na criação normal. Só o encaixe (PR 2) a ignora.
4. **Horizonte:** de hoje até hoje + 1 mês, em datas de São Paulo.
5. **"Qualquer um" (P04):**
   - "atendimentos ativos no dia" conta só os `AGENDADO` do barbeiro naquele dia;
   - o "a partir de" é por horário: o menor preço entre os barbeiros livres **naquele** horário;
   - empate por sorteio.
6. **Origem pelo canal do token:**
   - app: só quem tem perfil CLIENTE, e sempre para a própria conta;
   - painel: só ATENDENTE e ADMIN, com o cliente escolhido;
   - BARBEIRO não agenda (403);
   - ADMIN ou ATENDENTE pelo app agenda para si só se também for CLIENTE.
7. **Cliente da recepção:** cadastro rápido (nome e telefone, sem senha). O telefone de uma conta existente reaproveita a conta, que ganha o perfil CLIENTE.
   - A busca é por nome, sem diferenciar maiúsculas nem acentos, ou por dígitos do telefone, a partir de 3 caracteres.
8. **Agenda (`GET /v1/agenda`):** recebe `inicio` e `fim` como **datas** (`AAAA-MM-DD`, inclusive), num período de até 31 dias.
   - BARBEIRO vê só a própria agenda, sem o telefone do cliente (P02), mesmo pedindo outro barbeiro.
9. **Meus agendamentos:**
   - "próximos" = `AGENDADO` que ainda não terminou, do mais cedo para o mais tarde;
   - "histórico" = todo o resto, do mais recente para o mais antigo.

Refletido na SPEC 4.1 e 6.1 (v1.22), no ADR-0021 e em `docs/padroes/api.md`.
