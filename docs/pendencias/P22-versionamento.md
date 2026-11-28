# P22 — Versionamento da API e do app

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Cada cliente fica com a versão instalada. Se a API muda, quem não atualizou tem o app quebrado.

## Proposta
1. **API em `/v1`:** mudança incompatível vai para `/v2`; a `/v1` fica no ar por um período.
2. **Versão mínima obrigatória:** o app consulta `GET /v1/config/versao-minima` ao abrir e mostra "Atualize o app" se estiver abaixo. Deve existir na primeira versão.
3. **EAS Update (OTA):** só para correções de JavaScript; mudanças nativas exigem nova publicação.

## Perguntas
1. Por quanto tempo uma versão antiga da API fica no ar (sugestão: 3 meses)?
2. Quem pode liberar OTA em produção?

## Decisão
Proposta aceita, com ajuste:
1. Mudança incompatível vai para `/v2`; a `/v1` fica no ar por **1 mês** depois disso. A versão mínima obrigatória força a atualização do app.
2. Versão mínima obrigatória desde a primeira versão do app.
3. OTA (EAS Update): só o dev libera em produção, só para correções de JavaScript, depois de testar.
