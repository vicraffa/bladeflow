# P16 — Visões de faturamento

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Resposta anterior: "data do atendimento", com pedido de discutir melhor. O dinheiro da assinatura entra num dia e é consumido ao longo do ciclo, então uma só data não serve para tudo.

## Proposta: três visões
1. **Caixa:** o que entrou, por dia, unidade e forma; inclui avulsos, vendas e renovações. Data do pagamento. Bate com banco e maquininha.
2. **Produção:** atendimentos pela data do atendimento, por unidade e barbeiro, separando avulso de assinatura. Assinatura entra com o valor de tabela do serviço com aquele barbeiro.
3. **Assinaturas:** ativas, vendidas e renovadas no período, vencendo na semana, canceladas, uso dos créditos.

Pendências (concluídos sem pagamento e `NAO_ATUALIZADO`) em lista própria.

## Perguntas
1. As três visões atendem ao dono?
2. Precisa exportar (CSV/Excel)?
3. Barbeiro vê qual visão do próprio faturamento (ver P02)?

## Decisão
Proposta aceita: três visões (caixa, produção, assinaturas), cada uma com exportação CSV. O barbeiro vê a visão de produção filtrada nele (P02). Pendências ficam em lista própria.

## Detalhes (07/12/2026, implementação dos relatórios, ADR-0028)
- **Produção:** conta só atendimentos `CONCLUIDO`; o `NAO_ATUALIZADO` fica nas Pendências até ser corrigido. A assinatura entra pelo preço gravado no agendamento (o preço do serviço com aquele barbeiro na reserva), não pelo preço atual. O avulso já desconta o desconto do atendimento.
- **Período:** datas de São Paulo, até 366 dias.
- **Uso dos créditos:** por serviço, usados (atendimentos concluídos no período) e reservados (agendados no período), contra o total dos ciclos em vigor no último dia; serviço ilimitado aparece como tal.
- **CSV:** gerado pela API, com as mesmas permissões, pronto para o Excel em português.
