# Spec do MVP: Sistema de gestão e agendamento para barbearia

Versão: 1.33
Data: 20/12/2026

Histórico:
- 1.33: decidida P41 (a barbearia pode ter múltiplas unidades, não só duas; o sistema já não tinha limite, e só os textos mudam).
- 1.32: decidida P40 (troca de senha de quem está logado, no app e no painel: confere a senha atual, encerra as outras sessões e mantém a atual; 5 senhas atuais erradas em 15 min bloqueiam a troca, com contador por usuário separado do login; senha nova igual à atual é aceita; `GET /v1/me` traz o telefone; auditoria `SENHA_TROCADA`).
- 1.31: detalhes da Equipe (P27, ADR-0030): a Equipe marca ADMIN e ATENDENTE (BARBEIRO só pelo cadastro de barbeiro); reativação; sempre resta um ADMIN ativo; o ADMIN não desativa a si nem tira o próprio ADMIN; mudança de perfil encerra as sessões da pessoa; para tirar alguém da equipe, desativa-se a conta; telefone de cliente ganha os perfis.
- 1.30: detalhes dos relatórios (P16, ADR-0028): produção conta só atendimentos concluídos, com a assinatura pelo preço gravado na reserva e o avulso já com o desconto; período de até 366 dias em datas de São Paulo; créditos usados (concluídos) e reservados (agendados) por serviço contra o total dos ciclos em vigor; CSV gerado pela API.
- 1.29: rotas da rodada 3 do painel: lista de clientes com assinatura, último atendimento, próximo agendamento e filtro; ficha, correção de nome e observações, histórico do cliente e histórico de ciclos com o pagamento (ADR-0027). Sem regra nova.
- 1.28: rotas das pendências para o painel: lista "não atualizado" paginada e contagem das três abas (o contador do menu é a soma). Sem regra nova.
- 1.27: decidida P39 (pagamento do atendimento só depois do início e fora de cancelado e falta; atendimento pago não vira cancelado nem falta; sem valor devido não há pagamento nem gorjeta; pagamento do ciclo só se corrige, pelo ADMIN; valor calculado pela API; desconto pago muda pela correção; desconto total só pelo ADMIN; pendência "sem pagamento" paginada; texto do motivo do desconto na auditoria quando muda).
- 1.26: decidida P38 (cobertura por serviço e data; avulso só pela recepção; limite de futuros conta só os que usam a assinatura; devolução real no cancelamento; reservado e usado nos saldos; cobertura na disponibilidade). Passo 4 da seção 11 concluído.
- 1.25: decidida P37 (assinaturas em 2 PRs; sem crédito ou no limite de futuros a reserva é recusada; validações do plano; plano inativo renova; renovação de vencida redefine a data base; cancelamento no fim do último ciclo pago; status efetivo pelas datas; job horário).
- 1.24: decidida P36 (afetados por mudança de barbeiro; prévia e `idsPrevia` na confirmação; redistribuição sem a antecedência de 1 h; sem barbeiro com barbeiro anterior e motivo; listar e atribuir pela recepção).
- 1.23: decidida P35 (status finais não mudam, correção só a partir de NAO_ATUALIZADO; concluir e não compareceu só depois do início; cliente cancela pelo app até o início; prazo de cancelamento e "devolver mesmo assim" do ADMIN; encaixe só pelo painel, com confirmação fora da jornada ou em bloqueio e sempre dentro do funcionamento; job NAO_ATUALIZADO a cada 5 min).
- 1.22: decidida P34 (reserva: janela = funcionamento ∩ jornada com a exceção do dia; 1 h de antecedência também no painel, fora o encaixe; "qualquer um" conta os AGENDADO do dia e o "a partir de" é por horário; origem pelo canal do token; cadastro rápido e busca de clientes pela recepção; agenda por datas até 31 dias).
- 1.21: decidida P33 (cadastro da barbearia: realocação, bloqueio, jornada e inativação de barbeiro diretos até existir a agenda, que acrescenta a prévia e a redistribuição; barbeiro com telefone de conta existente reaproveita a conta; grade de 15 min nos horários; regras de inativação).
- 1.20: decidida P32 (cadastro pelo app com resposta neutra e SMS de orientação para número com conta; sem provedor de SMS na fase pessoal, envio desligado com 503 `ENVIO_INDISPONIVEL`; alerta ao ADMIN no teto diário; versão dos termos por configuração). Recuperação de senha encerra as outras sessões. Confirmação por código limitada a 20 por minuto por IP e 5 falhas em 15 min por telefone.
- 1.19: decidida P31 (limites de tentativa no login: 20 por minuto por IP, 5 falhas em 15 min por telefone, no máximo 4 verificações de senha simultâneas; 429 `LIMITE_TENTATIVAS`). Tabela técnica `bucket4j` (V3).
- 1.18: revisão da P18. A sessão do app dura 30 dias contados de cada renovação (deslizante); a do painel, 12 horas fixas desde o login. Primeiro ADMIN criado por variáveis de ambiente (ADR-0015).
- 1.17: decidida P30 ao escrever o esquema (V2): `agendamento.encaixe`, `agendamento_item.credito_devolvido_em`, jornada e horário de funcionamento sem sobreposição no banco, `usuario.anonimizado_em` com telefone nulo na conta anonimizada.
- 1.16: decidida P29 (pagamento do ciclo obrigatório no mesmo fluxo da contratação e da renovação; no máximo um ciclo futuro na renovação antecipada).
- 1.15: decidida P28 (motivo obrigatório na correção de pagamento, em `auditoria.motivo`; `auditoria.usuario_id` sempre do usuário autenticado, nulo só em job).
- 1.14: decidida P27 (atendente vê o relatório de caixa; tela Equipe para o ADMIN gerir usuários, perfis e desativação). Estrutura do painel v1 em `docs/painel-v1.md`.
- 1.13: infra trocada da AWS para uma VPS Hostinger em São Paulo com Docker Compose; backup contínuo com pgBackRest no S3 sa-east-1 (ADR-0014). Revistas P08 (conta Hostinger), P10 (dados em São Paulo, operadores Hostinger e AWS só para backup), P21 (alerta de job por heartbeat) e P23 (VPS no lugar do ECS Fargate; números mantidos).
- 1.12: banco trocado para PostgreSQL, com restrições de exclusão e índices únicos parciais no lugar das colunas geradas (ADR-0011); idempotência das operações (ADR-0012, nova seção 6.3); `notificacao.chave`; tabela técnica `chave_idempotencia`; janela de tolerância no refresh (ADR-0013). Nenhuma regra de negócio mudou.
- 1.11: arquitetura e padrões técnicos definidos (ARQUITETURA.md, padroes/, adr/); Java 21 + Spring Boot 4; MySQL 8.4; `notificacao.referencia_id`, `token_renovacao.familia_id` e tabelas técnicas.
- 1.10: decididas todas as pendências restantes em entrevista (P02, P04, P08 a P12, P16 a P25). Nenhuma pendência em aberto.
- 1.9: decidida P13 (encaixe conforme proposta; sempre com cliente cadastrado). Nenhuma pendência bloqueia mais o banco.
- 1.8: P03 e P26 decididas; telefone único com coluna gerada; tabela `pedido_exclusao`.
- 1.7: confirmado o bloqueio de agendamentos sobrepostos da mesma conta; P03 quase decidida (agendamentos anteriores ao cancelamento mantidos; admin pode desfazer).
- 1.6: decididas P01 (NAO_ATUALIZADO, conforme proposta), P05 (sem campo "para quem"; agendamento é sempre do titular) e P14 (realocação com redistribuição automática).
- 1.5: P14 simplificada (realocação imediata, sem data programada; agendamentos pendentes viram "sem preferência"); P05 parcialmente decidida (assinatura só para o titular).
- 1.4: decidida P14 (barbeiro alocado em uma unidade por vez, com histórico de alocação); P15 revista (um único pagamento e uma única forma por agendamento).
- 1.3: decididas P06 (ciclo em meses, fim exclusivo), P07 (uma assinatura ativa, garantida no banco) e P15 (pagamentos); P03 parcialmente decidida (cancelamento agendado por coluna, não por status).
- 1.2: consolidada após revisão.

> Fonte da verdade do projeto. Todas as pendências foram decididas; o histórico de cada decisão está em `docs/pendencias/Pxx-*.md`. Dúvida nova vira um arquivo novo (P35 em diante), marcado aqui como **[PENDENTE Pxx]**. Não implemente uma regra pendente sem confirmar.

## 1. Objetivo

Organizar a operação de uma barbearia com múltiplas unidades (P41). A gestão (agenda, barbeiros, serviços, planos e assinaturas) acontece em um painel web; os clientes agendam pelo aplicativo móvel. Todos os pagamentos são presenciais: o sistema registra pagamentos, mas não processa cobranças.

Projeto sob medida para um cliente. Não há multi-tenancy. Esta spec poderá servir de base para projetos parecidos no futuro.

## 2. Atores

- **Administrador:** configura unidades, barbeiros, serviços e planos; contrata, renova e cancela assinaturas; registra pagamentos; vê agenda e relatórios de todas as unidades. Quem renova assinatura para o cliente sempre tem acesso a um usuário admin.
- **Atendente (obrigatório):** acessa todas as unidades, com filtro por unidade; cria agendamentos e encaixes em nome de clientes (inclusive por telefone); controla os status dos agendamentos; registra pagamentos; acompanha as reservas do dia e comunica os barbeiros; vê o relatório de caixa (P27).
- **Barbeiro:** login simples no painel, somente leitura, com duas telas: a própria agenda do dia e o próprio faturamento (visão de produção filtrada nele). Não cria encaixe nem bloqueio, não vê agenda de colegas nem telefone de clientes.
- **Cliente:** cadastra-se, agenda, cancela, acompanha saldo e uso da assinatura e notificações. Não contrata, não troca e não pausa assinatura.

Não existe gestor por unidade.

## 3. Escopo

### 3.1 Painel de gestão (web, responsivo)

- Login com perfis (ADMIN, ATENDENTE, BARBEIRO), com perfis N:N por usuário
- Equipe (somente ADMIN): criar usuário da equipe (nome e telefone; primeiro acesso pela recuperação de senha), marcar os perfis ADMIN e ATENDENTE (a mudança encerra as sessões da pessoa), desativar (revoga as sessões) e reativar. Sempre resta um ADMIN ativo, e o ADMIN não desativa a si nem tira o próprio ADMIN. O usuário do barbeiro nasce no cadastro de barbeiro e o perfil BARBEIRO só muda lá (P27)
- Cadastro de unidades (nome, endereço, telefone, antecedência de cancelamento em horas)
- Cadastro de barbeiros e dos serviços que cada um faz, com preço por barbeiro. O telefone de uma conta existente (ex.: o dono, que também corta) reaproveita a conta, que ganha o perfil Barbeiro; sem conta, o barbeiro faz o primeiro acesso pela recuperação de senha (P33)
- Catálogo de serviços (nome, duração, preço de referência)
- Horário de funcionamento por unidade, com exceções por data (feriados, horários especiais)
- Alocação e realocação do barbeiro em uma unidade, com aviso de agendamentos pendentes antes de confirmar (ver 4.1)
- Jornada por barbeiro com mais de um intervalo por dia
- Bloqueios de horário por barbeiro. Horários de funcionamento, exceções, jornada e bloqueios seguem a grade de 15 minutos; intervalos do mesmo dia não se sobrepõem (P33)
- Tela de controle de agendamentos por dia, semana e mês, filtrável por unidade e barbeiro, onde a equipe altera os status
- Criação, edição e cancelamento de agendamentos, incluindo encaixe (ver 4.1)
- Lista de pendências: atendimentos concluídos com valor devido e sem pagamento válido, agendamentos em `NAO_ATUALIZADO` e agendamentos sem barbeiro após realocação
- Registro de pagamento presencial: dinheiro, Pix ou cartão (uma única forma por atendimento), com desconto, gorjeta e correção (ver 4.5)
- Cadastro de clientes com histórico de atendimentos e assinaturas
- Planos de assinatura: criação e edição
- Contratação, renovação e cancelamento de assinaturas (somente ADMIN)
- Lista de assinaturas ativas e das que vencem na semana
- Relatórios em três visões, todas com exportação CSV: **caixa** (o que entrou, pela data do pagamento, por dia, unidade e forma), **produção** (atendimentos concluídos pela data, por unidade e barbeiro, separando avulso de assinatura; assinatura entra pelo valor de tabela do serviço com aquele barbeiro, gravado na reserva) e **assinaturas** (vendidas, renovadas, vencendo na semana, canceladas, uso dos créditos)

### 3.2 Aplicativo do cliente (iOS e Android)

- Cadastro com telefone e senha, com verificação por código SMS e aceite da versão atual dos termos. A resposta é sempre a mesma; se o número já tem conta, o SMS orienta a usar "Esqueci minha senha" (P32). Sem o código confirmado, o cadastro expira em 1 hora
- Recuperação de senha por código SMS, também pelo painel. Cliente cadastrado pela recepção acessa o app usando esse fluxo no telefone já registrado. Definir a senha nova encerra todas as outras sessões
- Troca de senha de quem está logado, também pelo painel (`/conta`): pede a senha atual e a nova (8 a 128 caracteres); a sessão atual continua e todas as outras são encerradas. Senha nova igual à atual é aceita (P40)
- Escolha de unidade, serviço, barbeiro (ou "qualquer um", ver 4.1) e horário
- Saldo da assinatura com "usado" e "reservado" separados
- Agendamento usando assinatura quando coberto e com saldo; caso contrário, avulso pago presencialmente
- Cancelamento dos próprios agendamentos a qualquer momento (crédito devolvido só dentro do prazo)
- Notificações push e área de notificações dentro do app
- Exclusão de conta no app e também por página web
- Verificação de versão mínima obrigatória

### 3.3 Fora do escopo do MVP

- Pagamento online, gateway e cobrança recorrente
- Contratação de assinatura pelo app
- Troca de plano e pausa de assinatura (não existem, nem para o admin)
- Remarcação (cliente cancela e marca de novo)
- Cadastro retroativo de assinatura e importação de dados
- Restrições de uso do plano por dia, horário ou barbeiro (passo futuro)
- Bloqueio de cliente por faltas
- Venda de produtos e bebidas
- Fechamento de caixa diário (a visão de caixa ajuda na conferência manual)
- Comissão, fidelidade, cupons, estoque, avaliações, fotos, chat
- Multi-tenancy
- Contrato de suporte pós-entrada em produção (projeto experimental)

## 4. Regras de negócio

### 4.1 Agendamento

- Um agendamento pode conter um ou mais serviços (ex.: corte + barba) com o mesmo barbeiro, em sequência. A duração é a soma das durações.
- Um horário só pode ser reservado se estiver dentro da jornada do barbeiro, não bloqueado e sem sobreposição (inclusive parcial) com outro agendamento ativo dele.
- **Alocação (P14):** o barbeiro trabalha em uma única unidade por vez (`barbeiro.unidade_id`); nunca em mais de uma. Não há transferência programada: o admin aloca ou realoca, e a mudança vale na hora.
  - A jornada é do barbeiro, sem unidade: vale na unidade em que ele está alocado.
  - Ao criar um agendamento, `agendamento.unidade_id` precisa ser a unidade atual do barbeiro.
  - **Realocação:** antes de confirmar, o painel mostra ao admin os agendamentos pendentes do barbeiro (status `AGENDADO`, início no futuro), com data, cliente e unidade. Sem pendentes, a realocação é direta.
  - Se o admin confirmar com pendentes, na mesma transação: a unidade do barbeiro muda e cada agendamento pendente é marcado como "sem preferência" (`sem_preferencia = true`) e **redistribuído automaticamente**, permanecendo na unidade original:
    - Vai para outro barbeiro da unidade original que faça todos os serviços do agendamento e esteja livre no horário (jornada, bloqueios e sobreposição, como em qualquer reserva), escolhido pela regra do "qualquer um" (P04).
    - O preço gravado (`preco_snapshot`) não muda, mesmo que o novo barbeiro cobre outro valor. Crédito de assinatura reservado também não muda.
    - O cliente recebe notificação de que o barbeiro do agendamento mudou (sem dado pessoal no texto do push).
    - Se nenhum barbeiro puder assumir, o agendamento fica sem barbeiro (`barbeiro_id` nulo) e entra na lista de pendências do painel, para a recepção atribuir manualmente ou cancelar (cancelamento pela barbearia: devolve crédito e notifica). A redistribuição e a atribuição não pedem a antecedência de 1 h (P36).
    - Locks: `FOR UPDATE` no barbeiro realocado e em cada barbeiro de destino, sempre em ordem crescente de id, para evitar deadlock.
  - A realocação e cada agendamento alterado geram registro em `auditoria`; o histórico de unidades do barbeiro sai da auditoria.
  - O preço por barbeiro e serviço não depende da unidade.
- O barbeiro só pode ser escolhido para serviços que ele faz. O preço vem da combinação barbeiro + serviço e é gravado no agendamento no momento da reserva.
- Horários gerados em grade de 15 minutos. Não há tempo de limpeza entre clientes.
- Antecedência mínima para agendar: 1 hora, no app e no painel (só o encaixe ignora). Horizonte máximo: 1 mês (de hoje até hoje + 1 mês). Janela de um barbeiro no dia: funcionamento da unidade ∩ jornada; a exceção da data substitui a semana, e o atendimento inteiro cabe num único intervalo (P34).
- **Titular (P05):** todo agendamento é do cliente da conta; não existe agendamento para outra pessoa nem campo "para quem". A assinatura só pode ser usada pelo titular. Se, no dia, outra pessoa for atendida no lugar dele, o sistema não diferencia: o agendamento conta como do titular (status, crédito e histórico).
- **Sem sobreposição por conta:** uma conta não pode ter dois agendamentos ativos com horários sobrepostos, nem parcialmente (validado no backend, com `FOR UPDATE` também na linha do cliente, e garantido no banco por restrição de exclusão; ver seção 5). Permitir agendamentos simultâneos (caso pai e filho) fica para depois do MVP (seção 11).
- **Encaixe (P13):** agendamento criado pelo painel fora das regras normais. Pode ignorar a antecedência mínima de 1 hora; pode ficar fora da jornada do barbeiro ou em horário bloqueado, desde que quem cria confirme o aviso na tela (a confirmação fica na `auditoria`); **nunca** pode se sobrepor a outro agendamento ativo do barbeiro nem da mesma conta. O funcionamento da unidade continua obrigatório e o barbeiro é sempre escolhido (P35).
- Todo agendamento, inclusive encaixe, tem cliente cadastrado. Para quem não tem conta, a recepção faz um cadastro rápido (nome e telefone, sem senha), o mesmo cadastro pela recepção da seção 3.2; depois o cliente pode acessar o app pela recuperação de senha.
- **"Qualquer um" (P04):** entre os barbeiros livres que fazem todos os serviços, fica o que tiver menos atendimentos ativos no dia; empate por sorteio. Na escolha, o app mostra "a partir de R$ X" (menor preço possível); na confirmação, o nome do barbeiro e o preço exato. O agendamento fica com `sem_preferencia = true`. A mesma regra escolhe o destino nas redistribuições.
- **Mudanças com agenda futura (P12):** bloqueio, alteração de jornada ou inativação de barbeiro sobre agendamentos ativos seguem o fluxo da realocação: o painel mostra os afetados e o admin confirma; cada um é redistribuído com preço e crédito mantidos e o cliente é notificado; o que não couber vai para a lista de pendências. Mudança de duração de serviço não altera agendamentos existentes (vale a `duracao_snapshot`).
- **Inativações (P33):** unidade com barbeiro ativo não é inativada; barbeiro não é alocado em unidade inativa; serviço e barbeiro inativos somem do app. Até existir a agenda, realocação, bloqueio, jornada e inativação mudam o cadastro direto; o PR da agenda acrescenta a prévia e a redistribuição acima (ADR-0018).
- Status só pode ser marcado como concluído ou não compareceu após o horário de início.

### 4.2 Estados do agendamento

`AGENDADO → CONCLUIDO`, com saídas para `CANCELADO`, `NAO_COMPARECEU` e `NAO_ATUALIZADO`.

- Não existem `CONFIRMADO` nem `EM_ATENDIMENTO`.
- Sem tolerância de atraso.
- **`NAO_ATUALIZADO` (P01):** marca agendamentos que a equipe esqueceu de atualizar.
  - Job: agendamento ainda `AGENDADO` 1 hora depois do **fim** do horário passa para `NAO_ATUALIZADO`.
  - O crédito de assinatura continua reservado (nem usado, nem devolvido) até a correção.
  - Aparece na lista de pendências do painel.
  - A equipe corrige para `CONCLUIDO`, `NAO_COMPARECEU` ou `CANCELADO`, com auditoria. A partir daí vale a regra normal de cada status para o crédito.
  - No app, o cliente vê "Aguardando confirmação da barbearia", sem o crédito aparecer como usado nem como devolvido.
- A equipe corrige status pela tela de controle; toda correção é auditada.
- `CONCLUIDO`, `NAO_COMPARECEU` e `CANCELADO` são finais; a correção vale só a partir de `NAO_ATUALIZADO`. Concluir e não compareceu só depois do início do horário (P35).

### 4.3 Cancelamento

- O cliente pode cancelar pelo app a qualquer momento antes do início do horário, dentro ou fora do prazo; depois do início, só a barbearia cancela (P35).
- Dentro da antecedência configurada na unidade, o crédito de assinatura é devolvido. Fora dela, cancela sem devolver.
- Cancelamento feito pela barbearia (motivo da barbearia) sempre devolve o crédito e notifica o cliente.
- Pedido do cliente fora do prazo registrado pelo painel não devolve o crédito, salvo decisão do admin.
- O agendamento registra quem cancelou, a origem (APP/PAINEL), o motivo (CLIENTE/BARBEARIA) e quando.
- Falta (`NAO_COMPARECEU`) consome o crédito e não gera devolução. Cliente avulso não sofre bloqueio.
- Não há remarcação.

### 4.4 Assinaturas

- O admin cria, edita e precifica planos. Um plano tem nome, preço, duração, lista de serviços (quantidade por ciclo ou ilimitado) e máximo de agendamentos futuros simultâneos (configurável por plano).
- **Um cliente tem no máximo uma assinatura ativa.** Garantido por índice único no banco (ver seção 5), não só pela aplicação. Renovação antecipada não cria segunda assinatura: o ciclo futuro pertence à mesma assinatura.
- O ciclo é uma entidade própria (início, fim, preço pago, pagamento). Cada ciclo tem seus saldos.
- **Duração do ciclo (P06):** o plano tem duração em meses. O ciclo é o intervalo de datas `[inicio, fim)`, com `fim` exclusivo, no fuso de São Paulo: vale do início do dia `inicio` até 23:59 do dia anterior a `fim`.
  - `fim` = `data_base` + (N × duração) meses, onde `data_base` é a data de contratação e N é o número do ciclo. Quando o dia não existe no mês, usa o último dia do mês (comportamento de `LocalDate.plusMonths`).
  - Os ciclos são sempre calculados a partir da `data_base`, nunca do fim do ciclo anterior, para o vencimento não escorregar. Ex.: contratado em 31/01 → ciclos 31/01–28/02, 28/02–31/03, 31/03–30/04.
  - Dia do vencimento (para avisos e exibição) = último dia válido = `fim` − 1 dia. O app mostra "válido até dd/mm".
  - Atendimento é coberto se a data local do início do agendamento satisfaz `inicio <= data < fim`.
  - Renovar uma assinatura `EXPIRADA` redefine a `data_base` para a data da renovação.
- O crédito é **reservado na criação** do agendamento e devolvido conforme 4.3. O app mostra "usado" e "reservado".
- A assinatura só cobre atendimentos com data dentro do ciclo vigente.
- Créditos não usados expiram no fim do ciclo, sem acúmulo.
- Serviço ilimitado não consome crédito, mas respeita o máximo de agendamentos futuros do plano.
- A assinatura vale em todas as unidades.
- Renovação: gera novo ciclo com o contador de uso zerado (créditos cheios). Renovação antecipada começa no fim do ciclo atual. Assinatura `EXPIRADA` pode ser renovada mediante confirmação do pagamento pela equipe.
- **Pagamento junto (P29):** contratação e renovação registram, na mesma transação, o pagamento do ciclo (forma única, valor = preço atual do plano). Sem pagamento, o ciclo não é criado.
- **Um ciclo futuro no máximo (P29):** a renovação antecipada só é aceita se a assinatura ainda não tiver ciclo com início no futuro.
- Preço: sempre o preço atual do plano no momento da cobrança, para novas assinaturas e renovações.
- Edição de plano afeta apenas assinaturas e renovações futuras; ciclos já pagos permanecem iguais.
- Cancelamento vale no fim do ciclo, sem reembolso. Agendamentos que já reservaram crédito são mantidos. A assinatura continua `ATIVA` até o fim do ciclo, com `cancelamento_agendado_em` preenchido; enquanto ele estiver preenchido, não pode ser renovada. No fim do ciclo, passa para `CANCELADA`. Agendamentos feitos antes do cancelamento e dentro do ciclo permanecem, pois o ciclo já foi pago. O admin pode desfazer o cancelamento antes do fim do ciclo (limpa `cancelamento_agendado_em`, com auditoria). Até o fim do ciclo, o cliente também pode fazer novos agendamentos com a assinatura, nas regras normais (saldo e datas do ciclo).
- Não existe troca de plano nem pausa.
- Detalhes de validação, renovação, cancelamento e leitura: P37. Sem crédito ou no máximo de agendamentos futuros, a reserva com a assinatura é recusada; a recepção pode agendar como avulso (P37). Cobertura, avulso pela recepção, limite e devolução: P38.
- Serviço fora do plano é agendado como avulso.

### 4.5 Pagamentos

- Registrados pelo atendente ou pelo admin. Contratação e renovação somente pelo admin.
- Formas: dinheiro, Pix, cartão.
- Atendimento coberto por assinatura não gera registro de pagamento; a informação vem do agendamento.
- Cada pagamento grava unidade e quem registrou.
- **Um pagamento, uma forma:** cada agendamento tem no máximo um pagamento válido (não anulado), com uma única forma. Não existe pagamento dividido. O mesmo vale para cada ciclo de assinatura.
- **Desconto:** fica no agendamento (`desconto`, `motivo_desconto` opcional). Valor devido = soma de `preco_snapshot` dos itens avulsos − `desconto`. O `valor` do pagamento deve ser igual ao valor devido; para cobrar menos, a equipe registra desconto.
- **Quitação:** o atendimento está quitado quando tem um pagamento não anulado. Agendamento sem valor devido (totalmente coberto por assinatura ou com desconto total) não precisa de pagamento.
- **Gorjeta:** campo `gorjeta` do pagamento, na mesma forma do pagamento. Não entra no faturamento; aparece separada nos relatórios, atribuída ao barbeiro do agendamento.
- **Quando registrar (P39):** a partir do início do atendimento, em `CONCLUIDO`, `AGENDADO` ou `NAO_ATUALIZADO`; nunca em `CANCELADO` ou `NAO_COMPARECEU`. O valor é calculado pela API (o devido). Sem valor devido (coberto ou desconto total), não há pagamento nem gorjeta. Atendimento com pagamento válido não pode ser cancelado nem marcado como falta: anula-se o pagamento antes. Com pagamento válido, o desconto muda pela correção, e o valor acompanha. Desconto total (que zera o valor devido) só pelo ADMIN. O pagamento do ciclo de assinatura só é corrigido (forma e gorjeta, pelo ADMIN); a anulação dele fica para depois do MVP.
- **Correção:** atendente e admin podem editar valor, forma, gorjeta ou desconto, sempre com **motivo obrigatório** (P28). Cada correção gera um registro em `auditoria` com antes, depois, motivo e quem corrigiu. Um pagamento lançado por engano é anulado (`anulado_em`, `anulado_por`, `motivo_anulacao`), nunca apagado; depois disso, um novo pagamento pode ser registrado. Pagamento anulado não conta em nenhum total.
- Valores em `NUMERIC(10,2)`, nunca ponto flutuante.

### 4.6 Expiração e avisos

- Job diário (fuso de São Paulo) marca como `EXPIRADA` as assinaturas cujo ciclo terminou sem renovação, e como `CANCELADA` as que tinham cancelamento agendado. A validação de agendamento usa as datas do ciclo, nunca depende do job.
- A contratação também não depende do job: antes de criar uma assinatura, a mesma transação encerra (EXPIRADA ou CANCELADA) qualquer assinatura `ATIVA` do cliente cujo último ciclo já terminou.
- O cliente recebe notificação 7 dias antes do vencimento e no dia do vencimento (último dia válido, ver 4.4).
- Lembrete de agendamento 24 horas antes. Sem permissão de push, as notificações aparecem na área de notificações do app.
- Aviso de troca de barbeiro quando o agendamento é redistribuído por realocação (4.1).
- Cliente sem app não recebe lembrete automático no MVP; a atendente liga quando achar necessário.

## 5. Modelo de dados

- **unidade:** id, nome, endereco, telefone, antecedencia_cancelamento_horas, ativa
- **excecao_funcionamento:** id, unidade_id, data, abre (nulo = fechado), fecha, motivo
- **usuario:** id, nome, telefone (nulo só em conta anonimizada, P30), senha_hash (nula para cadastro pela recepção), telefone_verificado, criado_em, ativo, anonimizado_em (telefone único por índice parcial, ver restrições)
- **usuario_perfil:** usuario_id, perfil (ADMIN, ATENDENTE, BARBEIRO, CLIENTE)
- **codigo_verificacao:** id, usuario_id, telefone_destino, proposito (CADASTRO, RECUPERACAO, TROCA_TELEFONE), codigo_hash, expira_em, tentativas, usado
- **aceite_termos:** id, usuario_id, versao, aceito_em
- **dispositivo_push:** id, usuario_id, token, plataforma, atualizado_em
- **notificacao:** id, usuario_id, tipo, chave, referencia_id (agendamento ou ciclo que originou; nulo para avisos gerais), titulo, corpo, lida, criada_em. `chave` é única e identifica o fato que gerou o aviso (ex.: `lembrete:<agendamentoId>:<inicio>`, `vencimento-7d:<cicloId>`, `<tipo>:<eventoId>`): o mesmo fato notifica uma vez só, e fatos novos sobre o mesmo agendamento notificam de novo (ADR-0012)
- **barbeiro:** id, usuario_id, unidade_id (unidade atual), ativo
- **barbeiro_servico:** barbeiro_id, servico_id, preco
- **cliente:** id, usuario_id, observacoes (orientar a não registrar dados de saúde)
- **servico:** id, nome, duracao_minutos, preco_referencia, ativo
- **horario_funcionamento:** id, unidade_id, dia_semana, abre, fecha
- **jornada_barbeiro:** id, barbeiro_id, dia_semana (1 a 7, ISO: 1 = segunda), inicio, fim (várias linhas por dia, sem sobreposição, P30; vale na unidade atual do barbeiro)
- **bloqueio:** id, barbeiro_id, inicio, fim, motivo, criado_por
- **plano:** id, nome, preco, duracao_meses, max_agendamentos_futuros, ativo
- **plano_item:** id, plano_id, servico_id, quantidade_por_ciclo (nulo = ilimitado)
- **assinatura:** id, cliente_id, plano_id, status (ATIVA, EXPIRADA, CANCELADA), data_base (DATE), contratada_por, unidade_contratacao_id, cancelamento_agendado_em, cancelamento_agendado_por, cancelada_em, cancelada_por
- **ciclo_assinatura:** id, assinatura_id, numero, inicio (DATE), fim (DATE, exclusivo), preco_pago (o pagamento aponta para o ciclo por `pagamento.ciclo_assinatura_id`)
- **saldo_ciclo:** id, ciclo_id, servico_id, quantidade_total (nulo = ilimitado), quantidade_usada
- **agendamento:** id, unidade_id, cliente_id, barbeiro_id (nulo só quando a redistribuição não encontrou barbeiro), sem_preferencia (cliente escolheu "qualquer um" ou foi redistribuído), encaixe (só pelo painel, P30), inicio, fim, status, assinatura_id, desconto (padrão 0), motivo_desconto, criado_por, origem, criado_em, cancelado_por, cancelado_em, origem_cancelamento, motivo_cancelamento
- **agendamento_item:** id, agendamento_id, servico_id, preco_snapshot, duracao_snapshot, saldo_ciclo_id (nulo se avulso), credito_devolvido_em (quando o crédito voltou ao saldo; P30). Reservado = item coberto em agendamento `AGENDADO` ou `NAO_ATUALIZADO`; usado = `CONCLUIDO`, `NAO_COMPARECEU` ou cancelado sem devolução
- **pagamento:** id, unidade_id, agendamento_id (nulo para assinatura), ciclo_assinatura_id (nulo para avulso), valor, gorjeta (padrão 0), forma (DINHEIRO, PIX, CARTAO), registrado_por, registrado_em, anulado_em, anulado_por, motivo_anulacao
- **auditoria:** id, entidade, entidade_id, acao, antes (json), depois (json), motivo (texto, até 200; obrigatório na correção de pagamento, P28), usuario_id (sempre o usuário autenticado; nulo só em alteração feita por job), ocorrido_em
- **pedido_exclusao:** id, telefone, usuario_id (nulo se não encontrado), origem (APP, WEB), status (RECEBIDO, CONCLUIDO, RECUSADO), criado_em, processado_em, processado_por
- **Tabelas técnicas** (criadas por migration, usadas só pelas bibliotecas): `shedlock` (ShedLock), `event_publication` (eventos do Spring Modulith, ADR-0007), `bucket4j` (limites de envio de SMS), `chave_idempotencia` (`Idempotency-Key` dos `POST` de criação, 24 h, ADR-0012)
- **token_renovacao:** id, usuario_id, familia_id, token_hash, canal (APP, PAINEL), expira_em, criado_em, usado_em, revogado_em (rotação a cada uso; reutilização revoga a família, salvo dentro da janela de tolerância de 30 s, ADR-0013)

Restrições:
- Sem sobreposição de agendamentos ativos (`AGENDADO`) por barbeiro nem por conta: além do lock (6.2), restrições de exclusão `EXCLUDE USING gist (barbeiro_id WITH =, tstzrange(inicio, fim, '[)') WITH &&) WHERE (status = 'AGENDADO')` e a mesma por `cliente_id`. Agendamento sem barbeiro não conflita.
- Cadastro não verificado expira em 1 hora e libera o telefone.
- Telefone único entre contas verificadas e contas criadas pela recepção: índice único parcial `ON usuario (telefone) WHERE telefone_verificado OR senha_hash IS NULL`. Cadastro pelo app em um telefone já usado por conta da recepção é direcionado ao fluxo de recuperação de senha (3.2), que assume a conta existente. Na exclusão, o telefone é anonimizado e deixa de contar.
- No máximo uma assinatura ativa por cliente: índice único parcial `ON assinatura (cliente_id) WHERE status = 'ATIVA'`. Assinaturas expiradas e canceladas ficam fora do índice e não conflitam. A aplicação também valida antes, para dar uma mensagem clara; o índice é a garantia final contra duas contratações simultâneas.
- `ciclo_assinatura`: `UNIQUE (assinatura_id, numero)`; ciclos da mesma assinatura não se sobrepõem (restrição de exclusão sobre `daterange(inicio, fim, '[)')`).
- `pagamento`: exatamente um entre `agendamento_id` e `ciclo_assinatura_id` preenchido (`CHECK`); `valor > 0`, `gorjeta >= 0`.
- Um pagamento válido por agendamento e por ciclo: índices únicos parciais `ON pagamento (agendamento_id) WHERE anulado_em IS NULL` e `ON pagamento (ciclo_assinatura_id) WHERE anulado_em IS NULL`. Pagamentos anulados ficam no histórico sem bloquear o novo lançamento.
- `agendamento.desconto` entre 0 e a soma dos itens avulsos (validado na aplicação).
- Dados de exclusão de conta: anonimização mantendo registros financeiros. O nome vira "Cliente excluído", o telefone vira nulo e `anonimizado_em` é preenchido; o banco só aceita telefone nulo em conta anonimizada (P30).
- Jornada do barbeiro e horário de funcionamento da unidade sem intervalos sobrepostos no mesmo dia: restrição de exclusão sobre o tipo `intervalo_hora` (P30).
- Encaixe só em agendamento criado pelo painel (`CHECK`).
- Esquema completo, com todas as restrições: `api/src/main/resources/db/migration/V2__esquema_de_negocio.sql`.

## 6. Arquitetura técnica

> Detalhes técnicos, padrões de código e decisões: [`ARQUITETURA.md`](ARQUITETURA.md), [`padroes/`](padroes/) e [`adr/`](adr/README.md). Esta seção resume.

- **Backend:** Java 21 LTS, Spring Boot 4, Maven, monólito modular (Spring Modulith), API REST versionada (`/v1`), Spring Security com JWT, Spring Data JPA
- **Sessão (P18):** token de acesso de 15 minutos; token de renovação guardado em hash (`token_renovacao`), com 30 dias no app (contados de cada renovação) e 12 horas no painel (fixas desde o login), revogado no logout e ao desativar o usuário. O primeiro ADMIN nasce das variáveis `BLADEFLOW_ADMIN_INICIAL_*` na primeira subida (ADR-0015). Painel: cookie httpOnly, Secure, SameSite. App: Expo SecureStore. 2FA do admin opcional no MVP.
- **Banco:** PostgreSQL 18 com Flyway (ADR-0011)
- **Painel:** React + TypeScript + Vite, shadcn/ui + Tailwind; cliente de API gerado do OpenAPI
- **App:** React Native com Expo, EAS Build. OTA (EAS Update) só para correções de JavaScript, liberado só pelo dev depois de testar
- **Versionamento (P22):** mudança incompatível da API vai para `/v2`, e a `/v1` fica no ar por 1 mês depois disso. A versão mínima obrigatória do app força a atualização.
- **SMS:** provedor externo, escolhido quando o envio for implementado, atrás da interface `CanalVerificacao`; em desenvolvimento, um canal falso escreve o código no log. WhatsApp fica para depois do MVP (seção 11).
- **Push:** Expo Notifications, sem dado pessoal no texto
- **Infra:** VPS Hostinger no datacenter de São Paulo, com Docker Compose (Caddy com HTTPS e o painel estático, API em 1 instância, PostgreSQL); backup contínuo com pgBackRest num bucket S3 em sa-east-1; toda a infra descrita em código (OpenTofu + script pós-instalação) (ADR-0014). Na fase pessoal (P08), uma VPS KVM 1; homologação numa segunda VPS e custo mensal quando houver cliente.
- **Fuso:** tudo em America/Sao_Paulo, incluindo jobs
- **Jobs:** expiração, avisos de vencimento, lembretes, `NAO_ATUALIZADO`. Execução única com ShedLock, mesmo com várias instâncias; cada execução bem-sucedida avisa um serviço de heartbeat, e a falta do aviso gera alerta por e-mail.

### 6.1 Endpoints principais (exemplos)

- Conta de quem está logado (app e painel): `GET /v1/me` (nome, telefone e perfis), `PUT /v1/me/senha` (P40)
- App (rotas do próprio usuário): `GET /v1/me/agendamentos`, `GET /v1/me/assinatura`, `GET /v1/me/notificacoes`, `DELETE /v1/me`
- `GET /v1/unidades/{id}/disponibilidade?data=&servicoIds=&barbeiroId=` (sem barbeiroId = qualquer um)
- `POST /v1/agendamentos` (com `encaixe` pelo painel), `POST /v1/agendamentos/{id}/cancelamento`, `PATCH /v1/agendamentos/{id}/status`, `POST /v1/me/agendamentos/{id}/cancelamento` (P35)
- `POST|GET /v1/agendamentos/{id}/pagamentos` (`Idempotency-Key` no POST), `PUT /v1/agendamentos/{id}/desconto`, `PATCH /v1/pagamentos/{id}` (correção com motivo), `POST /v1/pagamentos/{id}/anulacao`, `GET /v1/pendencias/sem-pagamento` (P39), `GET /v1/pendencias/nao-atualizado` (paginada) e `GET /v1/pendencias/contagem` (as três abas e o total)
- `GET /v1/agenda?inicio=&fim=&unidadeId=&barbeiroId=` (datas, até 31 dias; barbeiro só a dele, P34), `GET /v1/agendamentos/{id}`, `GET /v1/me/agendamentos[/{id}]`; `GET /v1/agenda/grade?unidadeId=&data=` (ATENDENTE, ADMIN): moldura da grade do painel, com o funcionamento da data, o expediente de cada barbeiro (funcionamento ∩ jornada) e os bloqueios com o motivo
- `GET /v1/clientes?busca=&assinatura=COM|SEM|EXPIRADA` (lista com assinatura, último atendimento e próximo agendamento; busca vazia lista todos), `GET /v1/clientes/{id}` (ficha), `PATCH /v1/clientes/{id}` (nome e observações), `GET /v1/clientes/{id}/agendamentos` (histórico) e `POST /v1/clientes` (cadastro rápido), todos pela recepção (P34, ADR-0027)
- Prévias das mudanças de barbeiro (`.../realocacao/previa`, `.../inativacao/previa`, `.../bloqueios/previa`, `POST .../jornada/previa`), `idsPrevia` na confirmação; `GET /v1/pendencias/sem-barbeiro`, `GET|POST /v1/agendamentos/{id}/atribuicao[/barbeiros]` (P36)
- `GET|POST|PUT /v1/planos` (escrita ADMIN), `POST /v1/planos/{id}/inativacao|reativacao`
- `POST /v1/assinaturas`, `POST /v1/assinaturas/{id}/renovacao`, `POST /v1/assinaturas/{id}/cancelamento` (ADMIN), `DELETE /v1/assinaturas/{id}/cancelamento` (desfazer, ADMIN); `GET /v1/assinaturas?filtro=ATIVAS|VENCENDO`, `GET /v1/assinaturas/{id}`, `GET /v1/assinaturas/{id}/ciclos` (com o pagamento de cada ciclo), `GET /v1/clientes/{id}/assinatura` (recepção, P37)
- `GET /v1/relatorios/caixa`, `GET /v1/relatorios/producao`, `GET /v1/relatorios/assinaturas`, com `?de=&ate=&unidadeId=` (período de até 366 dias), e as mesmas com `.csv` (a atendente só acessa o caixa e o barbeiro só a produção dele, P27; ADR-0028)
- `GET|POST /v1/usuarios`, `PUT /v1/usuarios/{id}/perfis`, `POST /v1/usuarios/{id}/desativacao`, `POST /v1/usuarios/{id}/reativacao` (Equipe, ADMIN; ADR-0030)
- `GET /v1/config/versao-minima`
- Página web pública de pedido de exclusão de conta (grava em `pedido_exclusao`)

### 6.2 Concorrência (decidido: caminho simples)

- Criação de agendamento em transação: `SELECT ... FOR UPDATE` no cliente e no(s) barbeiro(s) (barbeiros por id crescente), checagem de sobreposição (`inicio < :fim AND fim > :inicio`, só status ativos), insert, commit.
- Garantia final no banco: as restrições de exclusão da seção 5 recusam qualquer sobreposição que escape da checagem.
- Consumo de crédito: `UPDATE saldo_ciclo SET quantidade_usada = quantidade_usada + 1 WHERE id = ? AND (quantidade_total IS NULL OR quantidade_usada < quantidade_total)`; zero linhas = sem saldo.
- Teste automatizado de concorrência obrigatório.

### 6.3 Idempotência (ADR-0012)

- **Transições de estado** (cancelar, alterar status, expirar, cancelar assinatura): `UPDATE ... WHERE id = ? AND status = <esperado>`. Os efeitos (devolução de crédito, auditoria, notificação) só acontecem se 1 linha mudar. Repetir uma transição já feita responde com o estado atual, sem erro e sem efeito; vale para clique duplo e para job concorrendo com ação manual.
- **Criação**: `POST /v1/agendamentos`, `POST /v1/agendamentos/{id}/pagamentos`, `POST /v1/assinaturas` e `POST /v1/assinaturas/{id}/renovacao` aceitam o header `Idempotency-Key`. A mesma chave em até 24 h devolve o recurso já criado; a mesma chave com outro corpo é recusada (`CHAVE_IDEMPOTENCIA_REUTILIZADA`).
- **Renovação**: o pedido informa o número do ciclo que será criado. Se esse ciclo já existe, a resposta é ele mesmo; se não é o próximo, `CICLO_DIVERGENTE`.
- **Realocação e mudanças com agenda futura (4.1, P12)**: a confirmação envia os agendamentos que o admin viu na prévia. Se a lista recalculada na transação for diferente, nada é aplicado e o painel mostra a lista nova para confirmar de novo (`CONFIRMACAO_NECESSARIA`).
- **Notificações**: cada aviso tem uma `chave` única; o push só é enviado quando a notificação é inserida pela primeira vez.

## 7. Requisitos não funcionais

- **Concorrência:** nenhuma dupla reserva, nem parcial, entre app e painel.
- **Consistência de saldo:** consumo e devolução em transação.
- **Autorização:** por perfil e por objeto, no backend. Cliente só acessa os próprios dados.
- **LGPD:** controladora: a barbearia; operadores: o dev e os fornecedores (Hostinger, servidor; AWS, só backups cifrados; SMS; Expo). Base legal de execução de contrato para o serviço; consentimento só para marketing, fora do MVP. Aceite de termos versionado; exclusão com anonimização. Canal dos titulares: e-mail da barbearia, respondido por ela e executado pelo dev. Política e termos escritos pela barbearia a partir de rascunho técnico do dev. Dados em São Paulo: servidor no datacenter da Hostinger em São Paulo e backups na AWS sa-east-1.
- **Segurança:** senhas com hash forte. **Login (P31):** 20 tentativas por minuto por IP; 5 falhas em 15 minutos bloqueiam o telefone por até 15 minutos (vale também para telefone inexistente; login certo não conta); no máximo 4 verificações de senha ao mesmo tempo; resposta 429 com "Muitas tentativas. Tente de novo em alguns minutos." e um limite adicional por IP na borda. SMS só para +55; código de 6 dígitos guardado em hash, válido por 5 minutos, com 5 tentativas; por número, 1 envio a cada 60 s e 5 por dia; por IP, 10 por hora; teto de 300 SMS por dia, que suspende os envios até o dia seguinte e avisa cada ADMIN por notificação no painel (P32); resposta neutra ("se o número estiver cadastrado, enviaremos o código"). Confirmação do código: 20 por minuto por IP e 5 falhas em 15 minutos por telefone, iguais com e sem conta (P32). **Troca de senha (P40):** 5 senhas atuais erradas em 15 minutos bloqueiam a troca por até 15 minutos (429), com contador por usuário, separado do login. Troca de número: código no número novo; sem acesso ao antigo e sem senha, só a atendente troca, presencialmente.
- **Responsividade:** o painel funciona no celular.
- **Backup e logs:** backup contínuo do banco com pgBackRest fora do servidor (perda máxima de 5 minutos, retenção de 7 dias, restauração testada), volta em algumas horas, logs por 30 dias, auditoria por cerca de 5 anos. Disponibilidade de 99%, sem plantão.
- **Disponibilidade:** mensagem clara ao usuário se o SMS estiver indisponível.

## 8. Publicação nas lojas

- Contas de desenvolvedor Apple e Google: só quando houver cliente, no CNPJ dele, com o dev como convidado; pedir o D-U-N-S logo no início (até ~30 dias). Na fase pessoal, o app é testado em builds de desenvolvimento do Expo, fora das lojas (P08).
- Política de privacidade e termos em URL pública
- Exclusão de conta no app e página web de pedido de exclusão
- Unidade demo oculta e conta de revisão já verificada
- Questionários Data safety (Google) e App Privacy (Apple)
- Ícones, capturas e descrições

## 9. Critérios de aceite

Lista em `docs/pendencias/P25-criterios-de-aceite.md`: os 20 critérios originais e os critérios 21 a 27, das decisões de 28/11/2026. O critério 20 (aprovação nas lojas) fica para a fase com cliente.

## 10. Implantação

- **Plano de virada (P24):** piloto em uma unidade por 2 a 3 semanas (unidade definida com o cliente), ajustes, depois as demais. Na semana da virada, a atendente recadastra pelo painel os agendamentos futuros marcados no método atual.
- **Assinantes existentes (P09):** entram no sistema na próxima renovação, como contratação normal. Até lá, seguem no controle antigo; agendamento feito no sistema nesse período é tratado como avulso, e a atendente resolve no balcão.

## 11. Próximos passos

1. Pendências: todas decididas (28 e 29/11/2026).
2. Modelar o banco e criar as migrations iniciais.
3. Primeiro incremento vertical: cadastro com SMS, disponibilidade por barbeiro e criação de agendamento com prevenção de sobreposição.
4. Consumo e devolução de créditos, com testes para falta, cancelamento, expiração e restrição de contratação ao admin. **Concluído** (P37, P38).

### Para depois do MVP

- **Agendamentos simultâneos da mesma conta** (ex.: pai e filho no mesmo horário, com barbeiros diferentes). A regra existia na v1.2 e foi adiada ao decidir que não se agenda para outra pessoa (P05). Retomar junto com a ideia de dependentes na conta, se o cliente pedir.
- **WhatsApp como canal** de verificação e de avisos, somado ou no lugar do SMS, depois de comparar custos (P20). A interface `CanalVerificacao` já prevê a troca.
- **Convite por SMS** para baixar o app, enviado a clientes agendados pelo painel (P11).
- **2FA obrigatório para o admin** (P18) e **Play Integrity / App Attest** no envio de SMS (P19).
