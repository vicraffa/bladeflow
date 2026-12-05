# Padrões de testes

## Princípios
- A SPEC é testável: cada regra de negócio tem ao menos um teste com o nome da regra.
- Testes de banco rodam em **PostgreSQL real** (Testcontainers, PostgreSQL 18, a mesma versão da VPS), nunca H2: locks, restrições de exclusão, índices únicos parciais, `CHECK` e `UPDATE` condicional só valem no banco real.
- Sem meta de cobertura em porcentagem. A cobertura obrigatória é a lista abaixo.
- Teste quebrado na `main` é prioridade sobre qualquer funcionalidade nova.
- **Teste de regressão para todo bug** encontrado, seja no código, em revisão de PR (inclusive a revisão automática) ou relatado:
  1. escrever o teste que reproduz o bug e confirmar que ele falha;
  2. corrigir e ver o teste passar;
  3. commitar o teste junto com a correção.

  O nome do teste descreve o comportamento certo, não o bug (ex.: `contaAtivaEBloqueadaDoMesmoJeitoMesmoComOCodigoCerto`). O teste nunca é removido depois.

## API
| Tipo | Ferramenta | Escopo |
|---|---|---|
| Unidade | JUnit 5 + AssertJ | Funções puras e entidades: cálculo de ciclo, transições de status, regra do "qualquer um", valor devido |
| Integração | `@SpringBootTest` + Testcontainers (container reutilizado entre classes) | Casos de uso com banco, autorização, migrations |
| Web | `@WebMvcTest` / MockMvc | Contrato HTTP: status, `codigo` do erro, validação |
| Arquitetura | Spring Modulith `verify()` + ArchUnit | Fronteiras de módulo, camadas, proibição de `now()` sem `Clock` |

- Nome do teste em português, descrevendo o comportamento: `deveDevolverCreditoQuandoCanceladoDentroDoPrazo()`. Estrutura dado / quando / então.
- Relógio fixo (`Clock.fixed(...)` em São Paulo) em todo teste que envolve tempo.
- Dados de teste por *builders* (`umAgendamento().doBarbeiro(b).em("2026-12-01T10:00")`), não por SQL solto.

### Obrigatórios (CLAUDE.md e critérios de aceite da P25)
- **Concorrência**: 20 requisições simultâneas para o mesmo barbeiro e horário → exatamente 1 sucesso (critério 3). Idem para a mesma conta com barbeiros diferentes (critério 24) e para duas contratações simultâneas (critério 22). Implementação com `ExecutorService` + `CountDownLatch`, cada thread com a própria transação.
- **Restrições do banco**: inserção direta pelo repositório (sem o caso de uso) de agendamento sobreposto do barbeiro, da conta e de ciclo sobreposto → violação de exclusão traduzida para o `codigo` certo; segunda assinatura ativa e segundo pagamento válido → violação de índice único.
- **Idempotência** ([ADR-0012](../adr/0012-idempotencia.md)):
  - cancelamento concorrente (10 threads) → 1 devolução de crédito e 1 auditoria; os demais recebem 200 com o mesmo estado;
  - renovação duplicada com o mesmo `numeroCiclo` → 1 ciclo; `numeroCiclo` errado → `CICLO_DIVERGENTE`;
  - mesma `Idempotency-Key` repetida (inclusive em paralelo) → 1 recurso e a mesma resposta; outro corpo → `CHAVE_IDEMPOTENCIA_REUTILIZADA`; tentativa que falhou não grava a chave;
  - job de `NAO_ATUALIZADO` e de expiração concorrendo com a ação manual → o estado final é o da ação, e o job não falha;
  - realocação com prévia divergente → nada aplicado e `CONFIRMACAO_NECESSARIA` com a lista nova;
  - evento reprocessado → 1 notificação e 1 push; o mesmo agendamento redistribuído duas vezes → 2 avisos.
- **Sessão**: refresh em paralelo dentro da janela de 30 s → as duas sessões continuam válidas; reutilização fora da janela → família revogada ([ADR-0013](../adr/0013-autenticacao.md)).
- **Reserva na agenda** (P34, ADR-0021): disponibilidade = funcionamento ∩ jornada menos bloqueios e ocupados, com 1 h e 1 mês; N pedidos simultâneos no mesmo barbeiro ou na mesma conta → 1 criado, os outros 409, nunca 500; "qualquer um" simultâneo nunca põe dois no mesmo barbeiro; mesma `Idempotency-Key` → o mesmo agendamento, outro corpo → 422, inclusive depois que o horário entrou na antecedência; cliente só os próprios (404), barbeiro só a dele e sem telefone.
- **Status e cancelamento** (P35, ADR-0022): cliente dentro e fora do prazo, barbearia sempre devolve e publica o evento sem dado pessoal, "devolver mesmo assim" só do ADMIN, cliente não cancela o de outro (404) nem depois do início; concluir só depois do início; finais não mudam; repetir não gera auditoria; cancelar × concluir simultâneos → um vence, nunca 500; job marca só o vencido há 1 h e perde para a correção manual simultânea; encaixe com e sem confirmação, sem antecedência, nunca sobreposto, só no funcionamento e só pelo painel.
- **Agenda futura** (P36, ADR-0023): prévia de cada mudança; sem `idsPrevia` ou com lista desatualizada → 422 e nada muda; redistribuído vai para o livre pelo "qualquer um" com o preço gravado mantido e `sem_preferencia`; sem destino fica sem barbeiro com motivo; bloqueio e jornada só mexem nos afetados; redistribui a menos de 1 h do início; realocação × reserva simultâneas nunca sobrepõem nem dão 500; atribuição só para quem faz os serviços e está livre, repetição sem efeito; só a recepção vê e atribui.
- **Assinaturas** (P37, ADR-0024): ciclos a partir da data base (31/01 não escorrega); só o ADMIN contrata, renova e cancela; uma ativa por cliente, inclusive com contratações simultâneas; vencida encerrada na hora sem o job; pagamento do ciclo na mesma transação; idempotência; renovação antecipada no fim do atual com o preço atual, um ciclo futuro no máximo, `CICLO_DIVERGENTE`, vencida redefine a data base; cancelamento agendado bloqueia a renovação e pode ser desfeito; job cancela o agendado e expira o resto; leitura pelo status efetivo; cliente só a própria.
- **Crédito na agenda** (P38, ADR-0025): serviço do plano consome 1 e ilimitado não consome; fora do plano é avulso no mesmo agendamento; sem saldo → 409 e nada gravado; limite conta só os da assinatura; avulso pelo painel passa e pelo app → 422; data fora do ciclo é avulsa e o ciclo futuro cobre; último crédito disputado → 1 leva; devolução no cancelamento uma vez só (cliente no prazo, barbearia, ADMIN), fora do prazo e falta consomem, `NAO_ATUALIZADO` segue reservado até a correção.
- **Pagamento do atendimento** (P39, ADR-0026): valor igual ao devido, com desconto e gorjeta; só depois do início e fora de cancelado e falta; coberto ou desconto total sem pagamento; um válido por atendimento, inclusive com duas atendentes ao mesmo tempo; idempotência; correção com motivo, antes, depois e autor, desconto recalcula o valor, sem mudança não audita; anulação sem apagar, repetida sem efeito, libera novo registro; atendimento pago não vira cancelado nem falta; ciclo: só ADMIN corrige e não se anula; pendência "sem pagamento" com o total e o filtro por unidade; barbeiro e cliente sem acesso.
- **Pendências do painel**: "não atualizado" paginada por início, só `NAO_ATUALIZADO`, sai da lista depois da correção; contagem das três abas com o total; filtro por unidade; barbeiro sem acesso; `tamanho` acima de 100 → 400.
- **Cadastro da barbearia** (P33, ADR-0018): escrita só do ADMIN (403 para ATENDENTE, BARBEIRO e CLIENTE em toda rota de escrita), listas para autenticados sem inativos; grade de 15 min e intervalos sobrepostos recusados; conta do barbeiro reaproveitada (ganha o perfil) ou criada sem senha; inativações e bloqueio encerrado; auditoria de toda escrita sem nome, telefone ou motivo de bloqueio.
- **Cadastro e código SMS** (P19, P32, ADR-0017): cadastro e recuperação respondem igual com e sem conta; código vale só o mais recente, por 5 min, com 5 tentativas e uso único; 60 s e 5 em 24 h por número, 10 por hora por IP; teto com 503 e um alerta por ADMIN; canal desligado não grava nem gasta limites; cadastro não confirmado some depois de 1 h; recuperação encerra as outras sessões; confirmações bloqueiam o número na 6ª falha com e sem conta, e o 21º pedido do IP no minuto.
- **Limites de login** (P31, ADR-0016): 5 falhas bloqueiam o telefone (inclusive inexistente) e liberam depois de 15 min; login certo não conta; o 21º login do mesmo IP no minuto recebe 429; a 5ª verificação de senha simultânea é recusada; nenhum telefone ou IP em claro na tabela `bucket4j`.
- **Crédito**: reserva na criação, devolução dentro do prazo, não devolução fora do prazo, falta consome, cancelamento pela barbearia devolve, `NAO_ATUALIZADO` mantém reservado, ilimitado respeita o máximo de futuros.
- **Ciclo**: 31/01 → 28/02 → 31/03 → 30/04; 29/02 em ano bissexto; atendimento no dia `fim` não coberto; renovação antecipada começa no fim do ciclo atual.
- **Autorização**: para cada rota, perfil errado → 403 e objeto de outro cliente → 404; contratação, renovação e cancelamento só ADMIN.
- **Realocação**: redistribuição mantém preço e crédito, notifica e deixa sem barbeiro o que não couber.
- **Pagamento**: um válido por agendamento; anulado libera novo; correção sem motivo → 400 `VALIDACAO`; correção e anulação gravam na auditoria o `usuario_id` do autenticado (mesmo que o corpo traga outro id) e o motivo (P28).
- **Jobs**: idempotentes (rodar duas vezes não duplica lembrete nem expiração) e com recuperação de execução perdida. Com relógio fixo, o job fica "parado" por várias janelas (ex.: 6 h sem rodar) e depois roda uma vez: todos os pendentes do período são tratados (`NAO_ATUALIZADO`, expirações, lembretes ainda no futuro, avisos de vencimento), e nada que já passou do prazo gera lembrete. Avisos de vencimento não saem fora das 08:00 às 20:00. Uma linha com erro não impede as outras do lote.
- **Logs**: nenhum telefone ou token nos logs dos testes de integração.

## Fronts
- Vitest / Jest + Testing Library para componentes e hooks com lógica; MSW para a rede.
- E2E (depois do primeiro incremento): Playwright no painel para os fluxos de agenda e pagamento; Maestro no app para cadastro e agendamento.

## Execução
- API: `./mvnw verify` (unidade + integração + arquitetura + Spotless).
- Fronts: `pnpm -r lint typecheck test`.
- O CI roda tudo em todo PR; nada é integrado com teste vermelho.
