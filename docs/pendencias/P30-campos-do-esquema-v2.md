# P30 — Campos e restrições definidos ao escrever o esquema (V2)

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim (V2)

## Contexto
Ao transformar a SPEC 5 na migration `V2__esquema_de_negocio.sql`, apareceram quatro lacunas no modelo:
- A agenda e o detalhe mostram a etiqueta "Encaixe", mas não havia campo para marcá-la; só a confirmação do encaixe ia para a auditoria.
- `saldo_ciclo.quantidade_usada` sobe na reserva e desce na devolução, mas nada registrava no item se o crédito de um agendamento cancelado foi devolvido. O app precisa separar usado de reservado, e o histórico precisa mostrar a devolução.
- A jornada tem várias linhas por dia, e nada impedia intervalos sobrepostos.
- A exclusão de conta anonimiza mantendo os registros financeiros, mas o modelo não dizia o que acontece com o telefone.

## Decisão
1. **`agendamento.encaixe`** (`BOOLEAN NOT NULL DEFAULT false`). Só pode ser verdadeiro com `origem = 'PAINEL'`, garantido por `CHECK`.
2. **`agendamento_item.credito_devolvido_em`** (`TIMESTAMPTZ`, nulo), preenchido quando o crédito volta ao saldo; só existe em item coberto (`saldo_ciclo_id` preenchido).
   - **Reservado:** item com saldo em agendamento `AGENDADO` ou `NAO_ATUALIZADO`.
   - **Usado:** item em `CONCLUIDO` ou `NAO_COMPARECEU`, ou cancelado sem devolução.
3. **Jornada sem sobreposição no banco.** Novo tipo `intervalo_hora` (range de `time`), com restrição de exclusão por barbeiro e dia da semana. O mesmo vale para o horário de funcionamento por unidade e dia.
4. **Anonimização:** `usuario.telefone` vira nulo, o nome vira "Cliente excluído" e a nova coluna `usuario.anonimizado_em` é preenchida. O banco só aceita telefone nulo em conta anonimizada.

Refletido na SPEC 5 (v1.17) e em `docs/padroes/banco.md`.
