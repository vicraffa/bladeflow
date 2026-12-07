# 0027 — Lista e ficha do cliente: leitura no `relatorio`, histórico na `agenda`, ciclos e pagamento no `assinatura`

**Status:** Aceito · **Data:** 2026-12-07

## Contexto
A rodada 3 do painel (painel-v1) mostra, para a recepção, a lista de clientes com a assinatura, o último atendimento e o próximo agendamento, com filtro de assinatura e paginação. Mostra também a ficha do cliente com os históricos de atendimentos e de ciclos, e o pagamento do ciclo, que o ADMIN corrige. Esses dados vêm de `cadastro`, `assinatura` e `agenda`. O `cadastro` não pode depender dos outros dois (ARQUITETURA 3). Um filtro entre módulos feito em memória também quebraria a paginação.

## Decisão
- **Lista e ficha (leitura) no `relatorio`**, que já pode ler todos os módulos. `GET /v1/clientes` e `GET /v1/clientes/{id}` ficam em `relatorio.ClientesDaRecepcaoVistos`.
  - Uma consulta SQL só de leitura (`ClientesVistosJdbc`) traz a conta, o vínculo, as observações, o último `CONCLUIDO` e o próximo `AGENDADO`. Ela também aplica o filtro e a paginação no banco.
  - O filtro de assinatura usa as datas do ciclo, sem depender do job: `COM` é uma `ATIVA` com ciclo que termina depois de hoje; `EXPIRADA` é quem já teve assinatura e não tem uma em vigor (inclui as canceladas); `SEM` é quem nunca assinou.
  - A situação mostrada vem de `assinatura.AssinaturasDosClientes`, a nova API pública do `assinatura`, com a mesma regra da tela de Assinaturas.
- **Edição no `cadastro`:** `PATCH /v1/clientes/{id}` corrige o nome (por `identidade.ContasDaEquipe.renomear`) e as observações. O telefone é o login e não muda por aqui. As observações ficam fora de logs e da auditoria (CLAUDE.md).
- **Histórico de atendimentos na `agenda`:** `GET /v1/clientes/{id}/agendamentos`, paginado, do mais recente ao mais antigo, só para a recepção.
- **Ciclos no `assinatura`:** `GET /v1/assinaturas/{id}/ciclos`. Cada `CicloResposta` passa a trazer o `pagamento` válido. Para isso, a porta `assinatura.PagamentoDoCiclo` ganha `validos(cicloIds)`, implementada pelo `pagamento` (mesmo padrão do ADR-0024). A dependência continua `pagamento → assinatura`.
- **Autorização:** ADMIN e ATENDENTE. O barbeiro e o cliente recebem 403, e o cliente continua só com as rotas `/v1/me`.

## Alternativas consideradas
- **Portas no `cadastro` implementadas por `agenda` e `assinatura`** (como `AgendaFutura`): o filtro de assinatura com paginação viraria uma busca de todos os ids, filtrada em memória.
- **Colunas desnormalizadas no `cliente`** (último atendimento, situação): duas fontes da mesma verdade, que dependeriam de job ou de eventos.
- **Manter a busca no `cadastro` e enriquecer no painel:** várias chamadas por página, e sem filtro.

## Consequências
- `relatorio → assinatura` usa só `AssinaturasDosClientes`; o resto da leitura é SQL direto, como os relatórios.
- Sem migration: as subconsultas usam o índice `idx_agendamento_cliente_inicio` (V2), e a busca por trecho já faz varredura, aceitável para o volume de uma barbearia (V5).
- Testes: `FichaDoClienteIT` (filtro com assinatura vencida sem o job, resumo, paginação, edição fora da auditoria, histórico, ciclos com pagamento, autorização).
