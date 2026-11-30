# P35 — Status, cancelamento e encaixe: detalhes que a SPEC não fixava

**Status:** Decidido (29/11/2026) · **Bloqueia o banco:** Não (a V2 já tem as colunas)

## Contexto
O segundo PR da agenda (cancelamento, mudanças de status, job `NAO_ATUALIZADO` e encaixe) precisou de regras que a SPEC 4.1 a 4.3, a P01 e a P13 deixavam em aberto.

## Decisão
1. **Status finais não mudam.** `CONCLUIDO`, `NAO_COMPARECEU` e `CANCELADO` são finais; pedir outro status responde 422 `STATUS_INVALIDO`. A correção vale só a partir de `NAO_ATUALIZADO` (P01). Erro de clique entre finais fica para quando aparecer.
2. **Concluir e não compareceu** só depois do início do horário (422 `ANTES_DO_INICIO`), como já dizia o `painel-v1.md`.
3. **Cancelar pelo app** vale até o início do horário; depois, só a barbearia cancela (422 `JA_COMECOU`). O "a qualquer momento" da SPEC 4.3 passa a ser "a qualquer momento antes do início, dentro ou fora do prazo".
4. **Prazo:** dentro = cancelado até `inicio − antecedência da unidade`. A resposta traz `dentroDoPrazo` e `devolveCredito` (barbearia sempre; cliente dentro do prazo; fora do prazo só com "devolver mesmo assim", que é do ADMIN).
5. **Crédito:** sem o módulo `assinatura`, todo agendamento é avulso. A devolução fica calculada e gravada na auditoria; a devolução real (`credito_devolvido_em`) entra com a assinatura.
6. **Correção para cancelado** pede o motivo, como o cancelamento.
7. **Aviso do cancelamento pela barbearia:** o caso de uso publica o evento `AgendamentoCanceladoPelaBarbearia` (só ids). O aviso ao cliente entra no PR das notificações. Até existir um ouvinte, o evento não fica guardado no registro de publicação: cancelamentos feitos antes disso não geram aviso (aceitável na fase pessoal, P08).
8. **Encaixe:** só pelo painel (422 `ENCAIXE_SO_NO_PAINEL`) e com barbeiro escolhido. Ignora a antecedência de 1 h. Fora da jornada ou em bloqueio exige `confirmoEncaixe` (422 `CONFIRMACAO_NECESSARIA` com `avisos`: `FORA_DA_JORNADA`, `HORARIO_BLOQUEADO`), e os avisos confirmados vão para a auditoria. O **funcionamento da unidade continua obrigatório** (422 `FORA_DO_FUNCIONAMENTO`), assim como a grade de 15 min e o horizonte de 1 mês.
9. **Job `NAO_ATUALIZADO`:** a cada 5 minutos, com ShedLock e auditoria em nome do sistema. Se o job e uma correção manual chegam juntos, a correção manual vale.

Refletido na SPEC 4.1, 4.2, 4.3 e 6.1 (v1.23), no ADR-0022 e em `docs/padroes/api.md`.
