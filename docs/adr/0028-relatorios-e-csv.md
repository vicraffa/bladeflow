# 0028 — Relatórios de caixa, produção e assinaturas, com CSV gerado pela API

**Status:** Aceito · **Data:** 2026-12-07

## Contexto
A SPEC (3.1, P16, P27) pede três visões com exportação CSV: caixa, produção e assinaturas. A atendente vê só o caixa, o barbeiro só a própria produção e o ADMIN tudo. Os dados vêm de `pagamento`, `agenda`, `assinatura` e `cadastro`, e o painel precisa de totais, de quebras por dia, forma, barbeiro e plano, e de um arquivo que abra direto no Excel em português.

## Decisão
- **Leitura no `relatorio`**, por SQL só de leitura (`RelatoriosJdbc`), como a lista de clientes (ADR-0027). Regras em `relatorio.Relatorios`, rotas em `RelatoriosController`.
- **Rotas:** `GET /v1/relatorios/caixa|producao|assinaturas?de=&ate=&unidadeId=` em JSON e as mesmas com `.csv`. Mesmas permissões e mesmo período nas duas formas. A produção aceita `barbeiroId` para o ADMIN; para o barbeiro, o filtro é sempre o próprio cadastro (sem cadastro, relatório vazio).
- **Período:** datas civis de São Paulo, `de` e `ate` inclusive, no máximo 366 dias (`VALIDACAO` fora disso). No SQL, o período vira instantes `[inicio, fim)` para usar os índices; o dia de cada linha é a data em São Paulo.
- **Caixa:** pagamentos não anulados pela data do registro, por dia, unidade e forma, separando atendimentos de ciclos de assinatura. Gorjeta à parte, fora do total.
- **Produção:** só `CONCLUIDO`, pela data do início. Avulso = itens sem crédito (ou com crédito devolvido) pelo preço gravado, menos o desconto do atendimento, nunca negativo. Assinatura = itens cobertos pelo preço gravado no agendamento, que é o preço do serviço com aquele barbeiro na reserva. Gorjeta do pagamento válido, atribuída ao barbeiro do atendimento.
- **Assinaturas:** por plano, em vigor no último dia do período (pelas datas do ciclo, sem depender do job), vendidas (ciclo 1 que começa no período), renovadas (ciclos seguintes), canceladas e receita dos ciclos. Vencendo: em vigor hoje com último dia pago nos próximos 7 dias. Créditos por serviço: usados (concluídos), reservados (agendados) e o total dos ciclos em vigor no último dia (ilimitado à parte). Filtro de unidade pela unidade da contratação; nos créditos usados e reservados, pela unidade do atendimento.
- **CSV:** UTF-8 com BOM, `;`, CRLF, vírgula decimal e datas `dd/MM/aaaa`, com `Content-Disposition` e nome `<visao>-<de>-a-<ate>.csv`. Uma tabela por visão: caixa por dia, unidade e forma; produção por barbeiro e unidade; assinaturas por plano.
- **Dinheiro no JSON:** string com 2 casas, como no resto da API.

## Alternativas consideradas
- **CSV no navegador:** duplicaria a formatação e as permissões no painel e no futuro app; a API já tem os dados e as regras.
- **`Accept: text/csv` na mesma rota:** um link direto ou um download com `fetch` fica mais simples com a rota `.csv`.
- **Preço atual do barbeiro na produção:** mudaria relatórios já fechados sempre que o preço mudasse.
- **Contar `NAO_ATUALIZADO` na produção:** ele continua nas Pendências até ser corrigido; contar antes inflaria a produção.

## Consequências
- Sem migration: as consultas usam `idx_pagamento_unidade_registrado_em`, os índices de `agendamento` por início e os de ciclo (V2). O volume de uma barbearia cabe em consultas agregadas por período.
- O painel exporta com um link para a rota `.csv` (a sessão vai no cookie).
- Testes: `RelatoriosIT` (caixa pela data em São Paulo sem o anulado, produção com avulso, assinatura e gorjeta, barbeiro só a própria, assinaturas por plano e créditos, vencendo, permissões, período e CSV).
