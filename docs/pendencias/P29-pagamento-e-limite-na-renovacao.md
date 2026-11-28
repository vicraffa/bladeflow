# P29 — Pagamento na contratação e na renovação; limite de renovação antecipada

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Ao desenhar as telas de assinatura (rodada 3 do painel), duas regras não estavam claras na SPEC 4.4:
- O pagamento do ciclo é registrado junto com a contratação e a renovação, ou pode ficar para depois?
- Quantos ciclos futuros a renovação antecipada pode criar?

## Decisão
1. **Pagamento junto e obrigatório.** Contratar ou renovar (somente ADMIN) exige registrar, na mesma transação, o pagamento do ciclo:
   - forma única;
   - `valor` igual ao preço atual do plano;
   - gravado em `pagamento.ciclo_assinatura_id`.
   Sem pagamento, o ciclo não é criado. Por isso não existe "ciclo sem pagamento" nem aba de pendência para isso.
2. **No máximo um ciclo futuro.** A renovação antecipada só é aceita enquanto a assinatura não tiver ciclo com início no futuro. Com um ciclo futuro já pago, Renovar fica indisponível até ele começar. Se a regra for violada, a API responde 409 `CICLO_DIVERGENTE`; o `numeroCiclo` esperado já não seria o próximo (ADR-0012).

Refletido na SPEC 4.4 (v1.16).
