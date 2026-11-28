# 0005 — Contrato OpenAPI e cliente TypeScript gerado

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
Dois fronts em TypeScript consomem a mesma API. Tipos escritos à mão se desatualizam em silêncio.

## Decisão
- A API gera o OpenAPI 3.1 a partir do código (springdoc-openapi), com os erros documentados por rota.
- O build exporta `pacotes/api-client/openapi.json`, que é **versionado**. O CI falha se o arquivo não corresponder ao código.
- `pacotes/api-client` gera os tipos com `openapi-typescript` e expõe um cliente `openapi-fetch`; painel e app usam esse pacote via TanStack Query.

## Alternativas consideradas
- **Clientes à mão**: menos ferramenta, mas sem garantia de contrato.
- **Orval (gera hooks prontos)**: menos código, mas acopla a geração à biblioteca de dados e gera muito código. Preferimos hooks pequenos, escritos por feature, sobre um cliente tipado.
- **Contrato primeiro (OpenAPI escrito à mão)**: mais rigor, porém duplica o trabalho para um único time.

## Consequências
- Mudança de contrato aparece no diff do PR (`openapi.json`) e quebra a compilação dos fronts afetados.
- Anotações de documentação nas rotas passam a ser obrigatórias.
