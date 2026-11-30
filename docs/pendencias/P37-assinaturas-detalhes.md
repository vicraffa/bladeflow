# P37 — Assinaturas: detalhes que a SPEC não fixava

**Status:** Decidido (30/11/2026) · **Bloqueia o banco:** Não (a V2 já tem as tabelas)

## Contexto
O primeiro PR das assinaturas (planos, contratação, renovação, cancelamento, ciclos, saldos, pagamento do ciclo e expiração) precisou de regras que a SPEC 4.4, 4.6 e a P29 deixavam em aberto.

## Decisão
1. **Assinaturas em 2 PRs:** este; depois a agenda passa a usar o crédito (reserva, devolução, falta, limite de futuros, cobertura na disponibilidade).
2. **Sem crédito ou no limite de agendamentos futuros, a reserva é recusada** (409 `SALDO_INSUFICIENTE` ou `LIMITE_AGENDAMENTOS_FUTUROS`). A recepção pode agendar como avulso, marcando isso no pedido (PR 2).
3. **Plano:** preço maior que zero com até 2 casas; duração de 1 a 24 meses; de 1 a 100 agendamentos futuros; pelo menos um serviço ativo, sem repetição; quantidade por ciclo de 1 a 100 ou vazia (ilimitado). Plano inativo não aparece para contratar (`PLANO_INDISPONIVEL`); as assinaturas dele seguem e **renovam** no preço atual.
4. **Renovação:**
   - numerada em sequência; o `numeroCiclo` precisa ser o próximo, e com ciclo futuro já pago é recusada (409 `CICLO_DIVERGENTE`);
   - em vigor: o ciclo novo começa no fim do último, contado a partir da `data_base`;
   - vencida (EXPIRADA, ou ATIVA com o último ciclo terminado): `data_base` = hoje e o ciclo novo começa hoje; volta a ATIVA, se o cliente não tiver outra ativa;
   - com cancelamento agendado: 422 `CANCELAMENTO_AGENDADO` (desfazer antes);
   - CANCELADA não renova (422 `STATUS_INVALIDO`): contrata-se outra.
5. **Cancelamento** vale no fim do **último ciclo pago** (inclusive um ciclo futuro já pago, sem reembolso). Só para assinatura em vigor.
6. **Leitura pelas datas:** ATIVA com o último ciclo terminado já aparece como EXPIRADA (ou CANCELADA) antes do job. A situação para o painel é `A_VENCER`, `VENCE_AMANHA`, `VENCE_HOJE`, `RENOVADA`, `CANCELAMENTO_AGENDADO`, `EXPIRADA` ou `CANCELADA`. "Vencendo na semana" = último dia válido até hoje + 6, sem ciclo futuro.
7. **Job de expiração** a cada hora (ARQUITETURA), com ShedLock e auditoria em nome do sistema.
8. **Leituras:** a recepção (ADMIN e ATENDENTE) vê todas; só o ADMIN altera. O cliente vê a própria em `/v1/me/assinatura` (a ativa ou a mais recente; sem nenhuma → 404).

Refletido na SPEC 4.4, 4.6 e 6.1 (v1.25), no ADR-0024 e em `docs/padroes/api.md`.
