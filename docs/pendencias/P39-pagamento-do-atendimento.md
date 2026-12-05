# P39 — Pagamento do atendimento: quando registrar, atendimento pago, gorjeta sem valor e pagamento do ciclo

**Status:** Decidido (04/12/2026) · **Bloqueia o banco:** Não (a tabela `pagamento` e os índices existem desde a V2)

## Contexto
O PR do pagamento do atendimento (SPEC 4.5, P15, P28) precisou de regras que a SPEC não fixava.

## Perguntas e decisões
1. **Em que status o pagamento é registrado?** Depois do início do atendimento, em `CONCLUIDO`, `AGENDADO` ou `NAO_ATUALIZADO`. Antes do início → 422 `ANTES_DO_INICIO`. `CANCELADO` e `NAO_COMPARECEU` → 422 `STATUS_SEM_PAGAMENTO` (vale também para o desconto).
2. **Atendimento com pagamento válido pode virar cancelado ou falta?** Não: 409 `PAGAMENTO_VALIDO`. A recepção anula o pagamento antes. Registrar pagamento, mudar desconto e mudar status travam a mesma linha do agendamento, então não correm entre si.
3. **Gorjeta em atendimento sem valor devido (100% coberto ou desconto total)?** Não, por ora: sem valor devido não há pagamento (422 `SEM_VALOR_DEVIDO`), e o `CHECK valor > 0` continua. Fica para depois do MVP, se a barbearia pedir.
4. **Pagamento do ciclo de assinatura neste PR?** Só a correção de forma e gorjeta, pelo ADMIN e com motivo; sem desconto (400). A anulação do pagamento do ciclo fica para depois (422 `ANULACAO_DE_CICLO_INDISPONIVEL`), porque mexe num ciclo já pago e nos créditos.
5. **O texto do motivo do desconto entra na auditoria?** Sim (revisão do PR #16): quando o motivo muda, o texto de antes e o de depois entram no snapshot (`motivoDesconto`), para não se perder. É texto livre, como o motivo da correção (P28): o painel orienta a não escrever dados pessoais. Sem mudança, o texto fica fora.
6. **A pendência "sem pagamento" é paginada?** Sim (revisão do PR #16): `pagina` e `tamanho`, como nas outras listas, e `aReceber` soma todas as páginas, com o cálculo feito no banco.
7. **Quem pode dar desconto total?** Só o ADMIN (revisão do PR #16). Desconto igual à soma dos avulsos dado pela atendente → 403 `SEM_PERMISSAO`, porque ele tiraria o atendimento das pendências sem pagamento. Desconto parcial continua permitido à atendente.

## Detalhes fixados na implementação
- O valor não é digitado: a API calcula o devido (itens avulsos − desconto). Desconto de 0 até a soma dos avulsos; `motivo_desconto` opcional, até 120.
- Com pagamento válido, o desconto muda só pela correção do pagamento, e o valor acompanha o novo devido. Uma correção que zera o devido é recusada (422 `SEM_VALOR_DEVIDO`): anula-se o pagamento.
- Correção sem mudança não gera auditoria. Anulação repetida devolve o estado atual, sem novo efeito (ADR-0012).
- Revisão do PR #16: gorjeta e desconto vão até 99999999.99 (acima disso, 400 `VALIDACAO`); a gorjeta é normalizada antes da `Idempotency-Key` ("5" = "5.00", ausente = "0"); desconto zerado apaga o motivo do desconto.
- "Quitado" no detalhe: pagamento válido ou nada a pagar. A pendência "sem pagamento" lista só os `CONCLUIDO` com valor devido e sem pagamento válido.

Refletido na SPEC 4.5 e 6.1 (v1.27), no ADR-0026 e em `docs/padroes/api.md` e `testes.md`.
