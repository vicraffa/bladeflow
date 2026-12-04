# P39 — Pagamento do atendimento: quando registrar, atendimento pago, gorjeta sem valor e pagamento do ciclo

**Status:** Decidido (04/12/2026) · **Bloqueia o banco:** Não (a tabela `pagamento` e os índices existem desde a V2)

## Contexto
O PR do pagamento do atendimento (SPEC 4.5, P15, P28) precisou de regras que a SPEC não fixava.

## Perguntas e decisões
1. **Em que status o pagamento é registrado?** Depois do início do atendimento, em `CONCLUIDO`, `AGENDADO` ou `NAO_ATUALIZADO`. Antes do início → 422 `ANTES_DO_INICIO`. `CANCELADO` e `NAO_COMPARECEU` → 422 `STATUS_SEM_PAGAMENTO` (vale também para o desconto).
2. **Atendimento com pagamento válido pode virar cancelado ou falta?** Não: 409 `PAGAMENTO_VALIDO`. A recepção anula o pagamento antes. Registrar pagamento, mudar desconto e mudar status travam a mesma linha do agendamento, então não correm entre si.
3. **Gorjeta em atendimento sem valor devido (100% coberto ou desconto total)?** Não, por ora: sem valor devido não há pagamento (422 `SEM_VALOR_DEVIDO`), e o `CHECK valor > 0` continua. Fica para depois do MVP, se a barbearia pedir.
4. **Pagamento do ciclo de assinatura neste PR?** Só a correção de forma e gorjeta, pelo ADMIN e com motivo; sem desconto (400). A anulação do pagamento do ciclo fica para depois (422 `ANULACAO_DE_CICLO_INDISPONIVEL`), porque mexe num ciclo já pago e nos créditos.

## Detalhes fixados na implementação
- O valor não é digitado: a API calcula o devido (itens avulsos − desconto). Desconto de 0 até a soma dos avulsos; `motivo_desconto` opcional, até 120.
- Com pagamento válido, o desconto muda só pela correção do pagamento, e o valor acompanha o novo devido. Uma correção que zera o devido é recusada (422 `SEM_VALOR_DEVIDO`): anula-se o pagamento.
- Correção sem mudança não gera auditoria. Anulação repetida devolve o estado atual, sem novo efeito (ADR-0012).
- "Quitado" no detalhe: pagamento válido ou nada a pagar. A pendência "sem pagamento" lista só os `CONCLUIDO` com valor devido e sem pagamento válido.

Refletido na SPEC 4.5 e 6.1 (v1.27), no ADR-0026 e em `docs/padroes/api.md` e `testes.md`.
