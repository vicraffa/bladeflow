# P36 — Agenda futura nas mudanças de barbeiro e pendência "sem barbeiro"

**Status:** Decidido (29/11/2026) · **Bloqueia o banco:** Não (`barbeiro_id` já aceita nulo)

## Contexto
O terceiro PR da agenda liga a prévia e a redistribuição às quatro mudanças de barbeiro (P12, P14, ADR-0018) e trata o que fica sem barbeiro. A SPEC 4.1 não fixava alguns detalhes.

## Decisão
1. **Afetados** são os `AGENDADO` do barbeiro com início no futuro, e:
   - realocação e inativação: todos (realocar para a unidade atual ou inativar quem já está inativo não afeta nada);
   - bloqueio: os que tocam o período;
   - jornada nova: os que deixam de caber em jornada nova ∩ funcionamento do dia.
2. **Prévia:** `GET .../realocacao/previa?unidadeId=`, `GET .../inativacao/previa`, `GET .../bloqueios/previa?inicio=&fim=` e `POST .../jornada/previa` (corpo = semana), só ADMIN.
3. **Confirmação:** `idsPrevia` vai como **parâmetro de query** nas quatro rotas (a jornada tem corpo em array). Sem afetados, a mudança passa sem `idsPrevia`. Lista diferente da recalculada → 422 `CONFIRMACAO_NECESSARIA` com `afetados` (ids) e nada é aplicado.
4. **A redistribuição não pede a antecedência de 1 h:** ela move um horário já marcado, e exigir 1 h jogaria nas pendências justamente os mais urgentes. Continua exigindo janela, bloqueios e sem sobreposição, na unidade original do agendamento, com a duração gravada nos itens.
5. **Sem destino:** `barbeiro_id` nulo, `sem_preferencia = true`, e a auditoria guarda o barbeiro anterior e o motivo (`REALOCACAO`, `INATIVACAO`, `BLOQUEIO`, `JORNADA`). O cliente não é avisado nesse momento; é avisado quando a recepção atribui (troca de barbeiro) ou cancela.
6. **Pendência "sem barbeiro":** `GET /v1/pendencias/sem-barbeiro`, `GET /v1/agendamentos/{id}/atribuicao/barbeiros` (livres e quem ficou de fora: `OCUPADO` ou `NAO_FAZ_O_SERVICO`) e `POST /v1/agendamentos/{id}/atribuicao`, para ATENDENTE e ADMIN. A atribuição também não pede a antecedência de 1 h, mantém preço e crédito, e repetir com o mesmo barbeiro não tem efeito.

Refletido na SPEC 4.1 e 6.1 (v1.24), no ADR-0023 e em `docs/padroes/api.md`.
