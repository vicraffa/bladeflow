# Painel v1: estrutura

Mapa de telas, rotas e menus do painel web (`painel/`). Regras de negócio na [SPEC](SPEC.md); padrões de código em [`padroes/frontend.md`](padroes/frontend.md). Designs no Figma: [BladeFlow — Painel v1](https://www.figma.com/design/FRfT7uz88IOO9kY8lLnMZQ), com as páginas Fundamentos, Componentes e Telas (uma faixa por rodada; o plano Starter permite só 3 páginas).

## Princípios
- **A recepção primeiro:** a Agenda do dia é a tela inicial da atendente e do admin, e toda ação comum fica a no máximo dois cliques dela.
- **Funciona no celular** (SPEC 3.1): 1440 px é a base, e toda tela funciona em 360 px sem rolagem horizontal.
- **O menu mostra só o que o perfil pode**, mas quem protege é a API. Usuário com mais de um perfil vê a união dos menus.
- **Estado na URL:** data, visão, unidade e barbeiro ficam na query string, para recarregar e compartilhar sem perder o contexto.
- **Sem atualização otimista** em agenda, saldo e pagamento ([frontend.md](padroes/frontend.md)): a tela espera a resposta da API.

## Rotas e perfis

| Rota | Tela | ADMIN | ATENDENTE | BARBEIRO |
|---|---|---|---|---|
| `/login`, `/recuperar-senha` | Acesso | ✓ | ✓ | ✓ |
| `/agenda?visao=dia\|semana\|mes&data=&unidade=&barbeiro=` | Agenda (tela de controle) | ✓ | ✓ | — |
| `/agenda/:id` (painel lateral sobre a agenda) | Detalhe do agendamento | ✓ | ✓ | — |
| `/pendencias?aba=sem-pagamento\|nao-atualizado\|sem-barbeiro` | Pendências | ✓ | ✓ | — |
| `/clientes`, `/clientes/:id` | Clientes e ficha (histórico, assinatura) | ✓ | ✓ | — |
| `/assinaturas?filtro=ativas\|vencendo` | Assinaturas; contratar, renovar e cancelar só ADMIN | ✓ | leitura | — |
| `/planos` | Planos | ✓ | — | — |
| `/cadastros/unidades` | Unidades, funcionamento e exceções | ✓ | — | — |
| `/cadastros/servicos` | Catálogo de serviços | ✓ | — | — |
| `/relatorios/caixa` | Caixa, com CSV | ✓ | ✓ | — |
| `/relatorios/producao`, `/relatorios/assinaturas` | Produção e assinaturas, com CSV | ✓ | — | — |
| `/equipe` | Usuários, perfis e desativação (P27). Abas Usuários e Barbeiros | ✓ | — | — |
| `/equipe/barbeiros`, `/equipe/barbeiros/:id` | Barbeiros: serviços e preços, jornada, bloqueios, alocação. Os endereços `/cadastros/barbeiros` redirecionam, mantendo `?unidade=` | ✓ | — | — |
| `/minha-agenda` | Agenda do dia do barbeiro, só leitura, sem telefone de cliente | — | — | ✓ |
| `/meu-faturamento` | Produção filtrada no barbeiro | — | — | ✓ |
| `/conta` | Dados só leitura, trocar senha (encerra as outras sessões, P40) e sair | ✓ | ✓ | ✓ |

Tela inicial após o login: `/agenda` (ADMIN, ATENDENTE) ou `/minha-agenda` (só BARBEIRO).

## Estrutura da tela
- **Menu lateral** (no celular, gaveta): Agenda, Pendências (com contador), Clientes, Assinaturas, Relatórios; o ADMIN vê também a seção "Gestão" com Planos, Cadastros e Equipe. Cadastros tem Unidades e Serviços; Equipe tem Usuários e Barbeiros. No rodapé ficam o nome do usuário, a Conta e o botão Sair.
- **Seletor de unidade** no topo: "Todas as unidades" ou uma unidade. Vai na URL e fica lembrado no aparelho. No celular, fica numa linha própria, abaixo do título.
- **Painéis laterais** para criar e ver agendamentos, sem sair da agenda. **Diálogos** só para confirmações (cancelar, encaixe, anular).
- **Toasts** com a mensagem do `codigo` do erro (mapa por feature) e mensagem genérica de reserva.

## Telas e regras que a interface precisa mostrar

### Agenda (`/agenda`)
- **Rolagem:** a página da Agenda não rola: a barra do topo e o cabeçalho ficam fixos e só a área da agenda rola (Dia, Semana, Mês e celular). Na grade, os nomes dos barbeiros ficam fixos ao rolar. Decisão do dono em 22/12/2026.
- Visão **Dia**: uma coluna por barbeiro da unidade e grade de 15 min, mais:
  - linha da hora atual;
  - bloqueios com fundo cinza, borda tracejada e o motivo escrito; fora da jornada (inclusive almoço) em cinza claro;
  - cartão com cliente, serviços, horário e status. A altura do cartão é proporcional à duração (15 min = 24 px);
  - etiquetas "Encaixe", "Qualquer um" e "Assinatura" quando couberem: cartões de 45 min ou mais. No cartão de 45 min com etiqueta, a linha de serviços sai para dar lugar às etiquetas; no de 30 min, aparecem só horário e cliente (decisão da revisão da rodada 1). Tudo aparece completo no detalhe.
  - status diferente de Agendado também aparece em texto no cartão (✓ Concluído, ✕ Não compareceu, ⚠ Não atualizado, ✕ Cancelado com o nome riscado).
- Seletor **Dia | Semana | Mês** no cabeçalho (no celular, acima da agenda), com a visão em `visao=` na URL; as setas andam um dia, uma semana ou um mês, e "Hoje" volta ao período de hoje.
- Visões **Semana** e **Mês**: contagem de agendamentos não cancelados por dia e barbeiro, montada de `GET /v1/agenda` com o período inteiro (até 31 dias) e a lista de barbeiros da unidade; linhas na mesma ordem do Dia (ativos da unidade, quem saiu e "Sem barbeiro"). Feitas direto no código e aprovadas por capturas (47 a 50).
  - Semana no desktop: tabela barbeiros × dias (segunda a domingo), com total por dia e por barbeiro, hoje destacado e "—" no zero. A célula abre o Dia com o barbeiro selecionado; o cabeçalho do dia abre o Dia inteiro.
  - Mês no desktop: calendário com o total do dia e até 3 barbeiros (quem tem mais primeiro), "+N" para os demais; dias de outros meses em branco. O clique abre o Dia.
  - No celular: a Semana é uma lista dos 7 dias com o total e os barbeiros; o Mês, um calendário compacto só com os totais. O toque abre o Dia. Os botões flutuantes "Encaixe" e "Novo" ficam também nessas visões, como no Dia.
  - Não marcam dia fechado (pediria a grade de cada dia) nem filtram por barbeiro.
- No celular: um barbeiro por vez (seletor em chips) em lista do dia, com a linha da hora atual, os intervalos livres ("Livre · 11:30–12:00 · Agendar", só a partir de 1 h depois de agora), o fora da jornada e os botões flutuantes "Encaixe" e "Novo". Os toasts sobem para não cobrir esses botões.
- Botões **Novo agendamento** e **Encaixe**.
- Montagem (painel PR 1): a moldura vem de `GET /v1/agenda/grade` (expediente e bloqueios do dia; a atendente não lê o cadastro do barbeiro) e os cartões de `GET /v1/agenda`. Ordem das colunas: barbeiros ativos da unidade, depois quem tem agendamento no dia mas saiu da unidade e, por último, "Sem barbeiro" quando houver. Um cancelado só aparece se o horário não foi reaproveitado por outro agendamento.

### Novo agendamento e encaixe (painel lateral)
No desktop é uma **página única com seções numeradas** (1 a 5) e rodapé fixo com "Cancelar" e "Confirmar". No celular, os mesmos passos em telas separadas, com barra de progresso, "Voltar" e "Continuar" (decisão da revisão da rodada 1).

Seções:
1. **Cliente:** busca por nome ou telefone, ou cadastro rápido com nome e telefone, sem senha (P13).
2. **Serviços:** um ou mais.
3. **Barbeiro ou "Qualquer um":** "Qualquer um" mostra "a partir de R$ X" (P04). Cada barbeiro mostra o preço total dos serviços com ele e quantos atendimentos tem no dia (mantido na revisão). Só aparecem barbeiros que fazem todos os serviços escolhidos, com uma linha explicando quem ficou de fora.
   - **Cobertura da assinatura** (decisão do dono em 22/12/2026): dos serviços escolhidos, os cobertos pelo crédito são os que `coberto(servicoId)` aprova; os outros são pagos.
     - Todos cobertos: o barbeiro mostra "Coberto pela assinatura"; "Qualquer um" mostra o mesmo texto, sem "a partir de".
     - Misto (ex.: Corte coberto e Barba paga): o barbeiro mostra só a soma da parte paga (ex.: R$ 20,00), com a linha cinza "Corte coberto" embaixo. "Qualquer um" mostra "a partir de R$ X" (a menor soma da parte paga) e a mesma linha.
     - Resumo com "Qualquer um": R$ 0,00 quando tudo está coberto; no caso misto, "a partir de R$ X", a menor soma da parte paga entre os barbeiros livres no horário escolhido. Com barbeiro escolhido, o resumo não muda.
     - No limite do plano, nada conta como coberto: aparecem os preços normais.
4. **Horário livre** na grade de 15 min, dentro do horizonte de 1 mês. Na criação normal, respeita a antecedência de 1 h.
5. **Resumo e confirmação:** barbeiro, preço exato e cobertura ("Coberto pela assinatura · usa 1 crédito" ou "Avulso · R$ X").

No **encaixe**, o passo 4 aceita horário fora da jornada ou bloqueado, com aviso e a caixa "Confirmo o encaixe" (registrada na auditoria). Sobreposição nunca é aceita: o erro `HORARIO_INDISPONIVEL` ou `AGENDAMENTO_SOBREPOSTO_CONTA` volta para o passo 4 com os horários atualizados. Todo envio leva `Idempotency-Key` ([frontend.md](padroes/frontend.md)).

### Detalhe do agendamento (painel lateral)
- Status com cor e texto. "Concluir" e "Não compareceu" só são habilitados depois do início (SPEC 4.1). `NAO_ATUALIZADO` mostra "Corrigir status".
- **Corrigir status** (a partir de `NAO_ATUALIZADO`): Concluído, Não compareceu, Cancelado pelo cliente ou pela barbearia. Como o horário já passou, cancelar pelo cliente fica sempre fora do prazo: se houver crédito, só o ADMIN vê "Devolver o crédito mesmo assim" (P35).
- **Cancelar:** abre um diálogo com o motivo (cliente ou barbearia) e o aviso de crédito:
  - motivo barbearia: devolve sempre;
  - motivo cliente dentro da antecedência da unidade: devolve;
  - motivo cliente fora da antecedência: não devolve, e só o ADMIN pode marcar "Devolver mesmo assim" (SPEC 4.3).
- **Valores:** itens avulsos e cobertos, desconto, valor devido, pagamento válido ou o botão "Registrar pagamento".
- **Histórico:** registros da auditoria, sem dado pessoal.

### Estados da Agenda
- **Vazio:** ícone, "Nenhum agendamento neste dia", a data e a unidade, e o botão "Novo agendamento".
- **Carregando:** esqueleto no formato da grade; sem girador de tela cheia.
- **Mensagens:** toast no canto inferior direito, com título e explicação pelo `codigo`. Exemplos: "Horário indisponível" (`HORARIO_INDISPONIVEL`), "O cliente já tem horário marcado" (`AGENDAMENTO_SOBREPOSTO_CONTA`), "Agendamento criado".

### Pendências (`/pendencias`)
- **Abas com contador:** Sem pagamento · Não atualizado · Sem barbeiro. O contador do menu é a soma das três. Filtro de unidade no topo ("Todas as unidades").
- Cada aba tem uma frase explicando o que entra nela e uma tabela com uma ação por linha:

| Aba | Colunas | Ação da linha |
|---|---|---|
| Sem pagamento | Atendimento, Cliente, Barbeiro · unidade, Serviços, Valor devido. No topo, "A receber" com a soma | Registrar pagamento |
| Não atualizado | Horário, Cliente, Barbeiro · unidade, Situação (status), Crédito / valor | Corrigir status |
| Sem barbeiro | Horário, Cliente, Origem (de quem era e por quê), Serviços, Preço gravado | Atribuir barbeiro |

- **Corrigir status** (diálogo): opções Concluído, Não compareceu e Cancelado. Cada uma explica o efeito para aquele agendamento, por exemplo "o corte avulso (R$ 40,00) passa para Sem pagamento". Aviso: "A correção fica no histórico, em nome de quem fez".
- **Atribuir barbeiro** (painel lateral):
  - aviso de por que ficou sem barbeiro;
  - lista com **só os barbeiros livres que fazem todos os serviços**, sem mostrar os ocupados (decisão da revisão da rodada 2), e uma linha explicando quem não aparece;
  - aviso de que o preço gravado e o crédito reservado não mudam e de que o cliente é avisado no app;
  - rodapé com "Cancelar pela barbearia" (o primeiro clique vira "Confirmar cancelamento") e "Atribuir a <barbeiro>".

### Pagamento (diálogos e detalhe)
- **Registrar pagamento:**
  - itens e desconto, com o link "Aplicar desconto";
  - **valor a cobrar fechado**, sempre igual ao valor devido. Para cobrar menos, aplica-se desconto (SPEC 4.5; mantido na revisão);
  - **forma única** (Dinheiro, Pix, Cartão) em blocos;
  - gorjeta opcional, na mesma forma, explicando que fica com o barbeiro e não entra no faturamento;
  - caixa "Total recebido" com o detalhe (atendimento + gorjeta);
  - botão "Registrar R$ X no <forma>".
- **Sem troco:** o painel não calcula troco nem "valor recebido"; isso fica com a atendente no balcão (decisão da revisão da rodada 2).
- **Pagamento registrado** (no detalhe): bloco verde "Pago no <forma> · valor + gorjeta", com quem registrou, quando e onde, e os botões "Corrigir" e "Anular". As correções aparecem abaixo, com autor, horário, motivo e antes e depois.
- **Corrigir pagamento:**
  - forma, desconto (com motivo opcional do desconto) e gorjeta;
  - **motivo da correção obrigatório** (P28), com o aviso para não escrever dados pessoais. "Salvar correção" fica desabilitado sem o motivo;
  - caixa com antes (riscado) e depois.
- **Anular pagamento:** aviso de que o pagamento não é apagado e deixa de contar nos totais, e motivo obrigatório. Depois da anulação, o detalhe mostra o pagamento anulado riscado no histórico e libera "Registrar pagamento" de novo.
- **Desconto:** no registro, pelo link "Aplicar desconto" (valor de 0 até a soma dos avulsos, motivo opcional); com pagamento válido, só pela correção. Desconto total, que zera o valor devido, só pelo ADMIN: o painel avisa antes de enviar (P39).
- **Pagamento do ciclo da assinatura:** a correção mostra só forma e gorjeta, e o botão "Anular" não aparece (P39).
- **"Registrar pagamento"** aparece a partir do início do atendimento, em Agendado, Concluído ou Não atualizado, com valor devido e sem pagamento válido (P39).

### Cadastros: prévia das mudanças de barbeiro (P12, P14, P36)
- Realocar, Inativar barbeiro, Bloquear e Salvar jornada consultam antes a prévia da API (`.../realocacao/previa`, `.../inativacao/previa`, `.../bloqueios/previa`, `POST .../jornada/previa`).
- Sem agendamentos afetados, a mudança é aplicada direto, sem diálogo.
- Com afetados, abre o diálogo "Agendamentos afetados": quantos são, a lista (data e hora, cliente, serviços) e a explicação "Cada agendamento vai para outro barbeiro livre da mesma unidade, com o mesmo preço e o crédito reservado. O que não couber fica em Pendências › Sem barbeiro, para a recepção atribuir ou cancelar." Ações: "Voltar" e, em vermelho (destrutivo), "Confirmar e realocar" / "Confirmar e inativar" / "Confirmar e bloquear" / "Confirmar e salvar jornada".
- A confirmação envia `idsPrevia`. Se a agenda mudou nesse meio-tempo (422 `CONFIRMACAO_NECESSARIA`), o diálogo mostra a lista nova com o aviso "A agenda mudou enquanto você revisava. Confira a lista atualizada e confirme de novo."
- Depois de aplicar, a agenda e as pendências são recarregadas.
- Feita direto no código com o catálogo de [`padroes/design.md`](padroes/design.md), sem Figma; aprovada por capturas em 1440 e 360 px em 22/12/2026.

### Rodada 3: regras já decididas (telas pendentes por limite do Figma)
- **Clientes:** busca por nome ou telefone, filtro de assinatura e tabela com Cliente, Assinatura (ou "Sem acesso ao app", ou "Expirada em…"), Último atendimento, Próximo agendamento e "Ver ficha".
- **Ficha do cliente:**
  - assinatura com ciclo atual e saldo por serviço, mostrando usado, reservado e disponível separados (ilimitado mostra o máximo de agendamentos futuros);
  - histórico de atendimentos e de ciclos;
  - dados do cliente, com a orientação de não registrar dados de saúde nas observações.
- **Contratar e renovar** (só ADMIN): o pagamento do ciclo é obrigatório no mesmo fluxo, pelo preço atual do plano (P29). A renovação antecipada começa no fim do ciclo atual; com um ciclo futuro já pago, Renovar fica indisponível (P29). Renovar uma assinatura expirada começa hoje e redefine a data base.
- **Cancelar** (só ADMIN): vale no fim do ciclo, sem reembolso. A assinatura segue ativa com "Cancelamento agendado", Renovar fica bloqueado e o ADMIN pode "Desfazer".
- **Assinaturas:** abas Ativas e Vencendo na semana. A situação de cada uma é "A vencer", "Vence amanhã", "Renovada · ciclo N pago" ou "Cancelamento agendado". A atendente vê tudo, mas sem os botões.
- **Corrigir o pagamento do ciclo** (só ADMIN, P39 item 4): fica na assinatura (ficha do cliente ou detalhe da assinatura), não no detalhe do agendamento, porque `GET /v1/agendamentos/{id}/pagamentos` só traz os pagamentos do atendimento. Reaproveita o diálogo "Corrigir pagamento" em modo "só forma e gorjeta", sem desconto e sem "Anular" (a anulação do ciclo fica para depois do MVP). A API expõe o pagamento do ciclo em `CicloResposta.pagamento` (`PagamentoDoCicloResposta`, com `id`, `forma`, `valor`, `gorjeta` e `registradoEm`), e o `id` é o usado no `PATCH /v1/pagamentos/{id}`.

## Decisões das revisões de design
| Rodada | Decisão |
|---|---|
| 1 | Cartão de 30 min mostra só horário e cliente; as etiquetas aparecem a partir de 45 min e no detalhe |
| 1 | Novo agendamento em página única com seções no desktop; em passos no celular |
| 1 | "Qualquer um" com "a partir de R$ X" e o número de atendimentos do dia por barbeiro: mantidos |
| 1 | Destaque trocado de âmbar para azul `#005c9e` |
| 1 | Azul do status Agendado (`#1d4ed8`) mantido, mesmo próximo do destaque, porque o status sempre aparece também em texto |
| 2 | Valor do pagamento fechado no valor devido; desconto para cobrar menos |
| 2 | Sem cálculo de troco no sistema |
| 2 | Atribuir barbeiro lista só os livres |
| 2 | Correção de pagamento com motivo obrigatório e autor na auditoria (P28) |

## Inventário das telas no Figma
Página **Telas**, em faixas por rodada (o plano Starter permite 3 páginas).

| Nº | Tela | Largura |
|---|---|---|
| 01 | Login | 1440 |
| 02 | Agenda do dia (menu lateral, barra de ferramentas, grade por barbeiro) | 1440 |
| 03 | Agenda do dia (um barbeiro por vez) | 360 |
| 04 | Novo agendamento (painel lateral sobre a agenda) | 1440 |
| 05 | Encaixe fora da jornada (cadastro rápido, aviso e confirmação) | 1440 |
| 06 | Novo agendamento, passo Horário | 360 |
| 07 | Detalhe do agendamento (painel lateral) | 1440 |
| 08 | Cancelar agendamento (diálogo, fora do prazo) | 1440 |
| 09 | Estados: vazio, carregando, mensagens | 1440 |
| 10 | Pendências · Sem pagamento | 1440 |
| 11 | Pendências · Não atualizado + Corrigir status | 1440 |
| 12 | Pendências · Sem barbeiro + Atribuir barbeiro | 1440 |
| 13 | Registrar pagamento (diálogo) | 1440 |
| 14 | Quadro do pagamento: registrado, corrigir, anular, anulado | quadro |
| 15 | Registrar pagamento | 360 |

Valores exatos dos fundamentos e o catálogo de componentes: [`padroes/design.md`](padroes/design.md).

## Rodadas de design
| Rodada | Telas | Situação |
|---|---|---|
| 1 | Login, estrutura, Agenda do dia (1440 e 360), Novo agendamento e encaixe (1440 e 360), Detalhe do agendamento, estados (vazio, carregando, erro) | Aprovada (destaque trocado para #005c9e) |
| 2 | Pendências (sem pagamento, não atualizado com correção, sem barbeiro com atribuição); registrar (1440 e 360), corrigir e anular pagamento | Aprovada (motivo obrigatório na correção, P28) |
| 3 | Clientes e ficha; assinaturas (contratar, renovar, cancelar, desfazer cancelamento) | Regras decididas (P29). Decidido em 07/12/2026: telas feitas direto no código com o catálogo de [`padroes/design.md`](padroes/design.md), sem Figma, e aprovadas por capturas em 1440 e 360 px (como os Cadastros) |
| 4 | Visão do barbeiro (360): minha agenda e meu faturamento | — |
| 5 | Planos, cadastros (unidades, serviços, barbeiros com jornada, bloqueios e prévias de realocação, P12/P14) e Equipe (barbeiros movidos de Cadastros para Equipe em 22/12/2026) | — |
| 6 | Relatórios: caixa, produção e assinaturas, com CSV | — |

**Cadastros (unidades, serviços, barbeiros com jornada, preços e bloqueios) fora da rodada 5:** feitos direto no código com o catálogo de [`padroes/design.md`](padroes/design.md), sem tela no Figma, e aprovados por captura de tela em 1440 e 360 px (aprovados em 22/12/2026). As prévias das mudanças de barbeiro (P12, P14, P36) também foram feitas direto no código, com a mesma aprovação por captura (aprovada em 22/12/2026). Desde 22/12/2026, os barbeiros estão em Equipe > Barbeiros (decisão do dono), e Cadastros tem só Unidades e Serviços.

## Fundamentos visuais
Resumo. Os valores exatos e o catálogo de componentes estão em [`padroes/design.md`](padroes/design.md).

| Item | Valor |
|---|---|
| Base | Neutros zinc do shadcn: fundo branco, superfície `#fafafa`, borda `#e4e4e7`, texto `#09090b` / secundário `#71717a` |
| Destaque | Azul `#005c9e` (`primary` e `ring`), texto branco por cima (`primary-foreground`), fundo de seleção `#e8f1f8` (`primary-subtle`). Só em ações principais, seleção, foco e links |
| Tema | Só claro na v1; tokens com os nomes do shadcn para o escuro entrar depois |
| Tipografia | Inter; tamanhos 12, 14, 16, 20, 24 |
| Espaçamento e forma | Múltiplos de 4 px; raio de 8 px (6 em itens pequenos, 12 em diálogo e toast); sombra só em painel lateral, diálogo, toast e botão flutuante |
| Status (cor + texto, nunca só cor) | `AGENDADO` azul · `CONCLUIDO` verde · `CANCELADO` cinza com nome riscado · `NAO_COMPARECEU` vermelho · `NAO_ATUALIZADO` âmbar com ícone de alerta · sem barbeiro roxo |
| Agenda | Bloqueio com fundo cinza e borda tracejada; fora da jornada em cinza claro; hora atual em vermelho |
