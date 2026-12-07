# Arquitetura

Visão técnica do BladeFlow. As regras de negócio estão na [SPEC](SPEC.md); os padrões de código, em [`padroes/`](padroes/); o porquê de cada escolha, em [`adr/`](adr/README.md).

## 1. Visão geral

```
 ┌──────────────┐     ┌──────────────┐
 │ App cliente  │     │ Painel web   │
 │ Expo / RN    │     │ React + Vite │
 └──────┬───────┘     └──────┬───────┘
        │ HTTPS /v1 (Bearer)  │ HTTPS /v1 (cookie httpOnly)
        └──────────┬──────────┘
                   ▼
          ┌─────────────────┐        ┌───────────────────┐
          │ API             │───────▶│ Provedor de SMS   │
          │ Spring Boot 4   │        └───────────────────┘
          │ monólito modular│        ┌───────────────────┐
          │                 │───────▶│ Expo Push Service │
          └────────┬────────┘        └───────────────────┘
                   │ JDBC
                   ▼
          ┌──────────────────┐
          │ PostgreSQL       │
          └──────────────────┘
```

- **Um único backend** (monólito modular, [ADR-0001](adr/0001-monolito-modular.md)) atende o app e o painel.
- **Duas interfaces** em TypeScript que consomem o mesmo cliente de API gerado do OpenAPI ([ADR-0005](adr/0005-contrato-openapi.md)).
- **Monorepo**: `api/`, `painel/`, `app/`, `pacotes/` (`api-client`, `dominio`, `config-eslint`), `infra/`, `docs/`, com pnpm workspaces para a parte TypeScript ([ADR-0008](adr/0008-frontends-e-monorepo.md)).

## 2. Stack

| Camada | Escolha |
|---|---|
| API | Java 21 LTS, Spring Boot 4, Maven, Spring Modulith, Spring Data JPA (Hibernate), Spring Security, Flyway, springdoc-openapi, ShedLock, Bucket4j |
| Banco | PostgreSQL 18 (contêiner na VPS e no Docker local), pgBackRest |
| Painel | React, TypeScript (strict), Vite, React Router, TanStack Query, react-hook-form + zod, shadcn/ui + Tailwind |
| App | Expo (SDK atual), Expo Router, TypeScript (strict), TanStack Query, react-hook-form + zod, NativeWind, expo-secure-store, expo-notifications |
| Contrato | OpenAPI 3.1 gerado pela API; cliente com `openapi-typescript` + `openapi-fetch` |
| Infra | VPS Hostinger (São Paulo), Docker Compose, Caddy, OpenTofu (providers Hostinger e AWS), S3 sa-east-1 só para backup e estado |
| CI/CD | GitHub Actions, imagens no GHCR, deploy por SSH |

A SPEC dizia "Java 17+": o Java 21 atende. O banco era o MySQL 8.4 ([ADR-0003](adr/0003-mysql-e-invariantes-no-banco.md)) e passou a ser o PostgreSQL, que garante no próprio banco a ausência de sobreposição e o "no máximo um" ([ADR-0011](adr/0011-postgresql-e-invariantes-no-banco.md)).

## 3. Módulos da API

Pacote raiz `com.bladeflow`. Cada módulo é um pacote de primeiro nível; o Spring Modulith verifica em teste que um módulo só usa a API pública de outro.

| Módulo | Responsabilidade | Tabelas |
|---|---|---|
| `identidade` | Usuários, perfis, login, tokens, códigos SMS, canal de verificação, limites de envio | usuario, usuario_perfil, codigo_verificacao, token_renovacao |
| `cadastro` | Unidades, funcionamento, serviços, barbeiros, preços, jornada, bloqueios, clientes (alterações sem impacto em agenda) | unidade, horario_funcionamento, excecao_funcionamento, servico, barbeiro, barbeiro_servico, jornada_barbeiro, bloqueio, cliente |
| `agenda` | Disponibilidade, agendamento, encaixe, cancelamento, status, "qualquer um", redistribuição. Também orquestra as alterações de cadastro que afetam a agenda (realocação, bloqueio, jornada, inativação), chamando `cadastro` na mesma transação | agendamento, agendamento_item |
| `assinatura` | Planos, assinaturas, ciclos, saldos, reserva e devolução de crédito | plano, plano_item, assinatura, ciclo_assinatura, saldo_ciclo |
| `pagamento` | Registro, correção e anulação de pagamentos | pagamento |
| `notificacao` | Dispositivos, área de notificações, push, lembretes e avisos | dispositivo_push, notificacao |
| `relatorio` | Visões de caixa, produção e assinaturas (só leitura) e exportação CSV | — (consulta as demais) |
| `privacidade` | Aceite de termos, pedido de exclusão, anonimização | aceite_termos, pedido_exclusao |
| `compartilhado` | Núcleo comum: auditoria, relógio, fuso, dinheiro, erros, segurança de requisição | auditoria |

### Dependências permitidas

```
agenda ──▶ cadastro (só `CatalogoDaAgenda`, ADR-0021; implementa a porta `cadastro.AgendaFutura`, ADR-0023), assinatura (só `CreditosDaAgenda`; implementa a porta `assinatura.UsoDosSaldos`, ADR-0025), compartilhado
cadastro ──▶ identidade (só `ContasDaEquipe`: conta e perfil do barbeiro e do cliente, nomes, contatos e busca; ADR-0018, ADR-0021)
pagamento ──▶ agenda (só `CobrancaDoAgendamento`; implementa a porta `agenda.PagamentosDaAgenda`, ADR-0026), assinatura (implementa a porta `assinatura.PagamentoDoCiclo`, ADR-0024 e 0027), identidade (só `ContasDaEquipe.nomes`), compartilhado
assinatura ──▶ cadastro, compartilhado
relatorio ──▶ (leitura) agenda, assinatura (só `AssinaturasDosClientes`; o resto por SQL só de leitura, ADR-0027), pagamento, cadastro
privacidade ──▶ identidade, agenda, assinatura, compartilhado
notificacao ──▶ (só eventos) ; identidade
todos ──▶ compartilhado
```

- **Sem ciclos.** Se dois módulos precisarem um do outro, a necessidade vira evento ou a regra muda de módulo.
- **Chamada síncrona** quando a operação precisa estar na mesma transação: criar agendamento reserva o crédito (`agenda` → `assinatura`) e grava auditoria (`compartilhado`).
- **Evento de domínio** quando o efeito pode acontecer depois do commit: notificações, push, lembretes ([ADR-0007](adr/0007-eventos-pos-commit.md)).

### Camadas dentro de um módulo

```
agenda/
├── AgendaApi.java              ← API pública do módulo (interface) e seus tipos
├── api/                        ← controllers REST, DTOs de entrada e saída
├── aplicacao/                  ← casos de uso (@Transactional), orquestração
├── dominio/                    ← entidades JPA com regras, enums, exceções de negócio
└── infra/                      ← repositories, consultas nativas, integrações externas
```

Detalhes em [`padroes/api.md`](padroes/api.md).

## 4. Decisões transversais

### Tempo ([ADR-0004](adr/0004-tempo-e-fuso.md))
- **Instantes** (início de agendamento, `criado_em`, `expira_em`): `Instant` no Java, `TIMESTAMPTZ` em UTC no banco.
- **Datas civis** (ciclo, exceção de funcionamento): `LocalDate`, sempre no calendário de São Paulo.
- **Horas de parede** (jornada, funcionamento): `LocalTime`, interpretadas em São Paulo.
- A API recebe e devolve `OffsetDateTime` com o deslocamento de São Paulo (ex.: `2026-12-01T14:30:00-03:00`) e datas como `AAAA-MM-DD`.
- Todo código obtém a hora de um `Clock` injetado. `Instant.now()` e `LocalDate.now()` sem relógio são proibidos (ArchUnit).
- Constante única `Fuso.SAO_PAULO`. Jobs com `zone = "America/Sao_Paulo"`.

### Dinheiro
- `BigDecimal` com escala 2, arredondamento `HALF_EVEN`; `NUMERIC(10,2)` no banco.
- Na API, valores trafegam como **string** (`"59.90"`), para o JavaScript não usar ponto flutuante. Nos fronts, formatação com `Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })`.

### Identificadores
- `BIGINT GENERATED ALWAYS AS IDENTITY` como chave. Os ids aparecem na API; a proteção contra acesso indevido é a autorização por objeto, não ids difíceis de adivinhar.
- Recurso de outro cliente responde **404**, nunca 403, para não confirmar que existe.

### Invariantes críticas ([ADR-0011](adr/0011-postgresql-e-invariantes-no-banco.md), [ADR-0012](adr/0012-idempotencia.md))
| Invariante | Garantia |
|---|---|
| Sem sobreposição por barbeiro e por conta | Transação com `SELECT ... FOR UPDATE` nas linhas do barbeiro e do cliente (ordem fixa: cliente, depois barbeiros por id) + checagem de intervalo; restrição de exclusão (`EXCLUDE USING gist`) como garantia final |
| Ciclos da assinatura sem sobreposição | `UNIQUE (assinatura_id, numero)` + restrição de exclusão em `daterange` |
| Saldo de crédito nunca negativo | `UPDATE` condicional em `saldo_ciclo`; zero linhas = sem saldo |
| Uma assinatura ativa por cliente | Índice único parcial |
| Um pagamento válido por agendamento/ciclo | Índices únicos parciais |
| Telefone único | Índice único parcial |
| Transição de estado aplicada uma vez | `UPDATE ... WHERE status = <esperado>`; efeitos só se 1 linha mudar |
| Criação não duplicada por novo envio | `Idempotency-Key` + `chave_idempotencia` (4 `POST` de criação) |
| Aviso e push enviados uma vez por fato | `notificacao.chave` única + `INSERT ... ON CONFLICT DO NOTHING` + ShedLock |

### Erros
- Formato **Problem Details** (RFC 9457), com o campo extra `codigo`, estável e em maiúsculas (ex.: `HORARIO_INDISPONIVEL`, `SALDO_INSUFICIENTE`). O front decide a mensagem pelo `codigo`, nunca pelo texto.
- 400 validação · 401 sem sessão · 403 perfil sem permissão · 404 não encontrado ou de outro cliente · 409 conflito de estado (sobreposição, saldo, assinatura ativa) · 422 regra de negócio violada · 429 limite de envio.
- Catálogo de códigos em [`padroes/api.md`](padroes/api.md#erros).

### Segurança ([ADR-0013](adr/0013-autenticacao.md))
- JWT de acesso (15 min) assinado pela própria API com chave assimétrica (EdDSA), validado pelo Spring Security como resource server.
- Token de renovação opaco, guardado em hash (`token_renovacao`): 30 dias no app, 12 h no painel; rotação a cada uso e revogação no logout e ao desativar o usuário. A reutilização de um token revoga a família, salvo dentro da janela de tolerância de 30 s; os fronts renovam em voo único.
- Painel: tokens em cookies `httpOnly; Secure; SameSite=Strict` + token CSRF. App: `Authorization: Bearer`, tokens no SecureStore.
- Senhas com Argon2id. Códigos SMS com HMAC-SHA256 e segredo do servidor.
- Perfil por `@PreAuthorize` no caso de uso; objeto pelo id do usuário autenticado (rotas `/v1/me`).
- Limites de login e de SMS com Bucket4j sobre PostgreSQL (funciona com mais de uma instância; ADR-0016, ADR-0017).

### Auditoria
- Gravada na mesma transação da alteração, por chamada explícita a `Auditoria.registrar(...)` no caso de uso.
- **Autor:** `usuario_id` vem de `UsuarioAutenticado`, nunca de dado enviado pelo cliente. Em job, fica nulo e a `acao` indica a origem do sistema (P28).
- **Motivo:** `motivo` é obrigatório quando a regra exige (correção de pagamento, P28). O caso de uso valida antes de gravar.
- `antes` e `depois` são snapshots de um DTO com os campos de negócio e ids, **sem dado pessoal** (nada de nome ou telefone).

### Observabilidade
- Logs em JSON (logging estruturado do Spring Boot), com `traceId` por requisição. Proibido logar telefone, nome, código, token ou corpo de requisição.
- Actuator: `health` (liveness/readiness) exposto; o resto, só na rede interna.
- Monitor externo de disponibilidade em `/actuator/health/readiness`; *heartbeat* ao fim de cada job e de cada backup (a ausência do aviso gera e-mail); alerta de disco acima de 80%; CPU e memória no painel da Hostinger. O teto diário de SMS alerta o admin pela própria aplicação. Métricas Micrometer ficam disponíveis no Actuator (rede interna), sem coletor por enquanto.

### Jobs
- **Jobs de negócio rodam dentro da API**, com `@Scheduled(zone = "America/Sao_Paulo")` + ShedLock (tabela `shedlock`). Ficam fora disso: cron da VPS chamando endpoint (exigiria endpoint interno com autenticação própria e horário fora do código) e processo avulso por execução (uma JVM por job disputando a VPS de 1 vCPU). O cron da VPS cuida só da manutenção do servidor ([`padroes/infra.md`](padroes/infra.md#cron-da-vps)).
- O ShedLock fica mesmo com uma instância: evita execuções sobrepostas (deploy, execução mais longa que o intervalo) e já serve para mais instâncias.
- Todo job é **idempotente**: rodar duas vezes não duplica efeito (`UPDATE` condicional com a condição completa e chaves únicas), e concorrer com uma ação manual não sobrescreve a ação.
- Todo job **se recupera sozinho**: seleciona **tudo o que está pendente** até agora, nunca só "o que é de hoje" ou "da última janela". Se a API estiver fora do ar num horário, a próxima execução faz o que faltou.
- Nenhuma validação de negócio depende de o job ter rodado.
- Cada execução bem-sucedida avisa o *heartbeat*; a falta do aviso no prazo gera e-mail.

| Job | Frequência | Seleção (recupera o que foi perdido) |
|---|---|---|
| `NAO_ATUALIZADO` | a cada 15 min | `status = 'AGENDADO' AND fim < agora - 1 h` |
| Expiração de assinatura | a cada hora | `ATIVA` sem ciclo que cubra hoje (com cancelamento agendado → `CANCELADA`; sem → `EXPIRADA`) |
| Avisos de vencimento (7 dias antes e no dia) | a cada hora, das 08:00 às 20:00 | ciclos cuja data de aviso já chegou, que ainda não venceram e não têm a notificação (`vencimento-7d:<cicloId>`, `vencimento-0d:<cicloId>`) |
| Lembrete de 24 h | a cada 15 min | agendamentos `AGENDADO` com início entre agora e agora + 24 h, sem a notificação `lembrete:<agendamentoId>:<inicio>` |
| Limpeza de `chave_idempotencia` | diária, 04:30 | `expira_em < agora` |

- Os avisos só saem das 08:00 às 20:00, para não notificar de madrugada. O lembrete sai a qualquer hora, porque segue o horário do agendamento.
- Lotes com limite de linhas por execução (ex.: 500), cada linha na sua própria transação: uma linha com erro não desfaz as outras e é tentada de novo na próxima execução.

## 5. Fluxos críticos

### Criar agendamento
0. Com `Idempotency-Key`: se a chave já foi usada com o mesmo corpo, devolve o agendamento já criado.
1. Valida a entrada e as regras que não dependem de lock (serviços do barbeiro, antecedência, horizonte, jornada, bloqueio).
2. Abre a transação: `FOR UPDATE` no cliente e, se for "qualquer um", escolhe o barbeiro e trava a linha dele.
3. Checa a sobreposição do barbeiro e da conta (`inicio < :fim AND fim > :inicio`, status ativos). As restrições de exclusão recusam no banco o que escapar.
4. Insere o agendamento e os itens com o preço e a duração gravados.
5. Para cada item coberto, `assinatura.reservarCredito(...)` (`UPDATE` condicional); falha → rollback com `SALDO_INSUFICIENTE`.
6. Auditoria; commit; evento `AgendamentoCriado` → notificação após o commit.

### Realocação e mudanças com agenda futura
1. `GET` de prévia: lista os agendamentos afetados (o painel mostra o aviso).
2. `POST` de confirmação com os `idsPrevia`: numa transação, trava o barbeiro de origem e os de destino em ordem crescente de id, redistribui pela regra do "qualquer um" (preço e crédito mantidos), marca `sem_preferencia`, deixa sem barbeiro o que não couber e grava auditoria. Se a lista recalculada diferir de `idsPrevia`, nada é aplicado (`CONFIRMACAO_NECESSARIA`).
3. Eventos `BarbeiroDoAgendamentoAlterado` → push após o commit.

## 6. Infraestrutura ([ADR-0014](adr/0014-infra-vps-hostinger.md))

```
   App / navegador ── HTTPS ──┐
                              ▼
   ┌─────────────── VPS Hostinger KVM 1 (São Paulo) ───────────────┐
   │  Docker Compose (rede interna)                                 │
   │                                                                │
   │  caddy :443 ──/v1──▶ api (Spring Boot) ──▶ postgres + pgBackRest
   │    └─ painel estático                          │               │
   └────────────────────────────────────────────────┼───────────────┘
                                                    │ WAL contínuo + backups (cifrados)
                                                    ▼
                                      S3 sa-east-1 (só backup e estado do OpenTofu)

   GitHub Actions ──▶ GHCR (imagem) ──SSH──▶ VPS          Monitor externo + heartbeat ──▶ e-mail
```

- Uma VPS com Docker Compose: Caddy (HTTPS automático e painel estático), API e PostgreSQL. Só o Caddy publica portas; o banco fica na rede interna.
- Segredos (senha do banco, chave JWT, segredo HMAC, chave do SMS, chaves do backup) em `/opt/bladeflow/.env` na VPS, nunca no repositório.
- Backup contínuo com pgBackRest no S3 sa-east-1: perda máxima bem abaixo de 5 minutos e recuperação para qualquer ponto dos últimos 7 dias (P23).
- Logs no `journald` com 30 dias de retenção; a auditoria fica no banco (cerca de 5 anos).
- OpenTofu cria a VPS (provider `hostinger/hostinger`) e os buckets; o script pós-instalação configura o servidor. Padrões em [`padroes/infra.md`](padroes/infra.md).

### Ambientes
| Ambiente | Quando | Diferenças |
|---|---|---|
| `local` | Sempre | Docker Compose com PostgreSQL; SMS falso (código no log); push desligado ou para o Expo Go |
| `pessoal` | Fase atual (P08) | Uma VPS KVM 1 na conta Hostinger pessoal; backup no S3 da conta AWS pessoal |
| `homologacao` | Quando houver cliente | Segunda VPS KVM 1, com banco próprio |
| `producao` | Quando houver cliente | Conta Hostinger e bucket S3 no nome da barbearia; mesmos módulos OpenTofu |

A configuração da API vem de variáveis de ambiente (perfis Spring `local`, `test` e `nuvem`); nada de segredo no repositório.
