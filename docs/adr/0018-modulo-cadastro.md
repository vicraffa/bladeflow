# 0018 — Módulo cadastro: dependência da identidade, listas gravadas por inteiro e operações diretas até a agenda

**Status:** Aceito · **Data:** 2026-11-29

## Contexto
O módulo `cadastro` implementa unidades, funcionamento, exceções, serviços, barbeiros, preços, jornada e bloqueios (SPEC 3.1). Na implementação foi preciso decidir:
- como o cadastro de barbeiro cria ou reaproveita a conta, que é do `identidade` (P27, P33);
- como gravar as listas semanais;
- como tratar a corrida que escapa da validação;
- o que fazer com as operações que, pela P12 e pela P14, dependem da agenda.

## Decisão
- **Dependência nova `cadastro → identidade`**, sem ciclo, porque o `identidade` não usa o `cadastro`.
  - O `identidade` expõe no pacote raiz (a API pública do módulo no Spring Modulith) a classe `ContasDaEquipe`, com dois métodos:
    - `garantirPerfil(nome, telefone, perfil)`, que devolve `(usuarioId, contaExistente)`;
    - `nomes(ids)`.
  - A tela Equipe vai reaproveitar a mesma classe.
  - `Telefone` saiu de `identidade.dominio` para `compartilhado`, porque os dois módulos normalizam telefones.
- **Listas semanais gravadas por inteiro:** o funcionamento da unidade, a jornada e os serviços do barbeiro são trocados com `PUT` da lista completa.
  - Na mesma transação: `DELETE` e `INSERT`, depois de travar a unidade ou o barbeiro com `SELECT ... FOR UPDATE`.
  - A validação (grade de 15 min, sem sobreposição) roda antes, sobre a lista inteira.
  - O `EXCLUDE` da V2 continua como garantia final.
- **Ordem das travas:** unidade, depois telefone, depois barbeiro. A realocação trava a unidade de destino e depois o barbeiro.
- **Conta por telefone serializada:** `ContasDaEquipe.garantirPerfil` usa a mesma trava por telefone do cadastro pelo app (`pg_advisory_xact_lock`), até o fim da transação. Sem ela, dois ADMINs criando barbeiro com o mesmo telefone novo, em unidades diferentes, recebiam 500 (revisão do PR #7, coberta por `BarbeirosIT`). O índice `uk_usuario_telefone` também é traduzido (409 `TELEFONE_EM_USO`) para quem ainda não trava.
- **Tradutor de restrições** (`compartilhado.erro.RestricoesDoBanco`), como pede `padroes/api.md`.
  - Uma `DataIntegrityViolationException` com o nome de uma restrição conhecida vira 409 com o `codigo` correspondente: `ex_*_intervalo` → `HORARIOS_SOBREPOSTOS`, `uk_barbeiro_usuario_id` → `JA_E_BARBEIRO`.
  - Restrição desconhecida continua 500, com log.
- **Transições de ativação por `UPDATE` condicional** (ADR-0012): `... SET ativo = :x WHERE id = :id AND ativo <> :x`. Repetir devolve o estado atual sem auditar de novo.
- **Autorização no caso de uso:** `@PreAuthorize("hasRole('ADMIN')")` nas classes de gestão e nas leituras restritas. A rota, a validação do corpo e a regra de negócio não decidem permissão.
- **Auditoria:** toda escrita grava uma linha com o `usuario_id` do token. Os snapshots levam ids, horários e valores, sem nome, telefone de pessoa ou motivo de bloqueio.
- **Catálogos sem paginação:** unidades, serviços e barbeiros são listas pequenas e limitadas (uma barbearia), devolvidas como array. As listas que crescem com o tempo (clientes, agendamentos) seguem a paginação de `padroes/api.md`.
- **Operações diretas até a agenda (P33):** realocação, bloqueio, troca de jornada e inativação de barbeiro mudam o cadastro direto, porque ainda não existe agendamento.
  - **Obrigatório no PR da agenda**, que passa a orquestrar essas rotas (ARQUITETURA 3):
    - `GET .../previa` com os agendamentos afetados;
    - `idsPrevia` no corpo, com `422 CONFIRMACAO_NECESSARIA` quando a lista mudou;
    - redistribuição pelo "qualquer um", com preço e crédito mantidos, e a lista de pendências;
    - travas em ordem crescente de id.
  - Até lá, não há como criar agendamento, e nenhuma regra fica descoberta.

## Alternativas consideradas
- **O `identidade` criar o barbeiro (`identidade → cadastro`):** o cadastro de barbeiro é tela e regra do cadastro (unidade, serviços), e a conta é o detalhe.
- **Criar e apagar itens um a um** (jornada, serviços): mais rotas e mais estados intermediários; a tela sempre edita a semana inteira.
- **Deixar realocação, bloqueio, jornada e inativação para o PR da agenda:** nenhuma rota mudaria de contrato depois, mas a barbearia não poderia ser configurada até lá.

## Consequências
- O contrato dessas quatro rotas ganha campos no PR da agenda (`idsPrevia`), e o painel precisa da prévia antes de confirmar.
- Testes obrigatórios: `UnidadesIT`, `ServicosIT`, `BarbeirosIT`, `AutorizacaoDoCadastroIT`, `IntervaloTest` e `RestricoesDoBancoTest`.
