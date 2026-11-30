# 0024 — Assinaturas: porta do pagamento do ciclo, datas a partir da data base e encerramento sem o job

**Status:** Aceito · **Data:** 2026-11-30

## Contexto
A contratação e a renovação precisam gravar o pagamento do ciclo na mesma transação (P29), mas a ARQUITETURA fixa `pagamento → assinatura`. Os ciclos precisam de datas estáveis (P06) e nenhuma regra pode depender do job (CLAUDE.md).

## Decisão
- **Porta `assinatura.PagamentoDoCiclo`**, implementada pelo `pagamento` (`PagamentosDeCiclo`), com `Propagation.MANDATORY`. Mesmo padrão do ADR-0023: a dependência continua `pagamento → assinatura`. Um pagamento válido por ciclo é garantido pelo índice `uk_pagamento_ciclo_valido`; correção e anulação vêm no PR de pagamentos.
- **Datas (`assinatura.dominio.Ciclos`):** ciclo `k` desde a `data_base` = `[base + (k−1)·d, base + k·d)`, com `plusMonths` sempre a partir da base. Como a renovação de uma vencida redefine a base e a numeração continua, `k` conta os ciclos que começam na base ou depois.
- **Travas:** contratação e renovação travam o cliente (`CatalogoDaAgenda.travarCliente`) e, na renovação, a linha da assinatura. Duas contratações simultâneas: a segunda espera e recebe 409; o índice `uk_assinatura_cliente_ativo` é a garantia final. O tradutor de restrições converte o índice, os do ciclo e o do pagamento.
- **Encerramento sem o job (`EncerramentoDeAssinatura`):** a contratação e a renovação encerram na hora a ativa vencida; o job horário usa o mesmo componente. É um bean à parte porque o caso de uso do ADMIN tem `@PreAuthorize` e o job não tem usuário.
- **Status efetivo nas leituras:** a resposta calcula pelas datas, então o painel e o app nunca mostram "ativa" uma assinatura vencida esperando o job.
- **JDBC** (como as listas do cadastro): as tabelas são simples, e as transições são `UPDATE ... WHERE status = ...` (ADR-0012).
- **Idempotência** na contratação e na renovação, como na reserva (ADR-0012).

## Alternativas consideradas
- **Inverter para `assinatura → pagamento`:** o pagamento de agendamento precisa ler a cobertura da assinatura, e o ciclo voltaria.
- **Registrar o pagamento depois do commit por evento:** um ciclo poderia existir sem pagamento, o que a P29 proíbe.
- **Datas a partir do fim do ciclo anterior:** o vencimento escorrega em meses curtos (31/01 → 28/02 → 28/03).

## Consequências
- Testes obrigatórios: `CiclosTest`, `PlanosIT`, `ContratacaoIT` (com a corrida e a idempotência) e `RenovacaoECancelamentoIT` (com o job).
- A agenda passa a reservar e devolver crédito no PR 2, pela API pública do `assinatura`.
