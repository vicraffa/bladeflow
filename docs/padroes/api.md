# Padrões da API (Java / Spring Boot)

Complementa a [arquitetura](../ARQUITETURA.md). Em caso de dúvida, a regra mais simples que respeite a SPEC vence.

## Projeto
- Java 21, Spring Boot 4, Maven com Maven Wrapper (`./mvnw`). Pacote raiz `com.bladeflow`.
- **Versões fixadas no `pom.xml`** (atualizações pelo Renovate):
  - Spring Boot **4.2.0** e Spring Modulith **2.2.0** (GA; o start.spring.io sugeria um milestone);
  - springdoc-openapi **3.2.1**, ShedLock **7.12.0**, ArchUnit **1.5.1** e spotless-maven-plugin **3.12.0**;
  - Tink **1.24.0** (Ed25519 no Nimbus) e BouncyCastle `bcprov-jdk18on` **1.87** (Argon2id e chave pública Ed25519), ADR-0015;
  - Bucket4j `bucket4j_jdk17-postgresql` **8.23.0** (limites de tentativa, ADR-0016);
  - PostgreSQL JDBC, Flyway e Testcontainers 2.x gerenciados pelo Boot;
  - imagem `postgres:18` nos testes e no `compose.yaml`.
- `compartilhado` é um módulo **aberto** (`@ApplicationModule(type = OPEN)`): todos os módulos usam seus subpacotes, como `erro`. Os demais módulos são fechados.
- Eventos do Modulith na estrutura atual (`event_publication` v2), criada pela V1; `spring.modulith.events.jdbc.schema-initialization.enabled=false`.
- Um módulo de negócio = um pacote de primeiro nível (`com.bladeflow.agenda`). Teste `ModularidadeTest` com `ApplicationModules.of(BladeflowApplication.class).verify()`.
- Formatação automática: Spotless com google-java-format (estilo AOSP, 4 espaços). `./mvnw spotless:apply` antes do commit; o CI roda `spotless:check`.
- Análise: ArchUnit para as regras abaixo; avisos do compilador tratados como erro (`-Werror` com `-Xlint:all`, exceto `processing` e `serial`).

## Idioma e nomes
- **Domínio em português, termos técnicos em inglês**: `Agendamento`, `CicloAssinatura`, `cancelar()`, `AgendamentoController`, `AgendamentoRepository`. Eventos são records nomeados pelo fato no particípio, sem sufixo: `AgendamentoCriado`, `AssinaturaRenovada`.
- Sem acento em identificadores (`Notificacao`, `situacao`). Comentários e mensagens em português, com acento.
- Casos de uso: verbo no infinitivo + objeto: `CriarAgendamento`, `CancelarAgendamento`, `RealocarBarbeiro`. Uma classe por caso de uso com um método público `executar(...)`.
- DTOs: `<Acao><Recurso>Request` / `<Recurso>Response` (ex.: `CriarAgendamentoRequest`, `AgendamentoResponse`). Sempre `record`.

## Camadas
| Camada | Pode | Não pode |
|---|---|---|
| `api` (controller) | Validar a entrada (`@Valid`), chamar **um** caso de uso, mapear para o Response | Regra de negócio, `@Transactional`, acessar repository |
| `aplicacao` (caso de uso) | `@Transactional`, `@PreAuthorize`, orquestrar entidades, repositories e APIs de outros módulos, gravar auditoria, publicar evento | Conhecer HTTP (`HttpServletRequest`, `ResponseEntity`) |
| `dominio` | Entidades JPA com regras e transições de estado (`agendamento.cancelar(motivo, origem, quem, agora)`), enums, exceções de negócio | Chamar repository, serviço ou relógio do sistema (recebe `Instant agora` por parâmetro) |
| `infra` | Repositories Spring Data, consultas nativas (locks, `UPDATE` condicional), clientes HTTP externos | Regra de negócio |

- A API pública de um módulo fica no pacote raiz dele (`agenda/AgendaApi.java` + tipos), com o mínimo necessário. Subpacotes são internos.
- Entidade JPA nunca sai do módulo nem aparece em Response; outros módulos recebem ids ou records.
- Mapeamento manual (método estático `AgendamentoResponse.de(agendamento)`); sem MapStruct.

## Persistência
- `spring.jpa.open-in-view=false`; `ddl-auto=validate` (o esquema vem só do Flyway).
- Associações `@ManyToOne(fetch = LAZY)`; sem `@OneToMany` bidirecional, exceto agregado claro (`Agendamento` → `AgendamentoItem`, com `cascade = ALL, orphanRemoval = true`).
- Locks e operações de concorrência são **consultas explícitas** e nomeadas no repository:
  ```java
  @Query(value = "SELECT id FROM barbeiro WHERE id IN (:ids) ORDER BY id FOR UPDATE", nativeQuery = true)
  List<Long> travarBarbeiros(@Param("ids") Collection<Long> ids);

  @Modifying
  @Query(value = """
      UPDATE saldo_ciclo SET quantidade_usada = quantidade_usada + 1
      WHERE id = :id AND (quantidade_total IS NULL OR quantidade_usada < quantidade_total)
      """, nativeQuery = true)
  int consumirCredito(@Param("id") long id);
  ```
- Sem `@Version`/lock otimista nas regras da SPEC 6.2: o caminho decidido é o lock pessimista, com as restrições de exclusão como garantia final ([ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md)).
- **Transições de estado por `UPDATE` condicional** ([ADR-0012](../adr/0012-idempotencia.md)): o repository expõe `int cancelar(id, ..., Collection<Status> esperados)`; o caso de uso só devolve crédito, audita e publica evento se o retorno for 1. Se for 0, relê: no estado de destino → devolve o estado atual (200); em outro estado → `STATUS_INVALIDO`.
- Violações de restrição (`23P01` exclusão, `23505` único) são traduzidas pelo nome da restrição para o `codigo` 409 correspondente, num único tradutor em `compartilhado`.
- Leitura: métodos `@Transactional(readOnly = true)`; projeções em record para listas e relatórios.

## Tempo e dinheiro
- `Clock` injetado (bean em `compartilhado`); proibido `Instant.now()`, `LocalDate.now()`, `LocalDateTime` em entidade (ArchUnit).
- `Instant` para momentos, `LocalDate` para datas civis, `LocalTime` para horas de parede. Conversões só via `Fuso.SAO_PAULO`.
- Cálculo de ciclo numa função pura: `Ciclos.fim(dataBase, numero, duracaoMeses)` (SPEC 4.4), com testes de borda (31/01, 29/02, 31/12).
- `BigDecimal` com `Dinheiro.de("59.90")`; nunca `new BigDecimal(double)`; comparar com `compareTo`, não `equals`.

## REST
- Base `/v1`. Recursos no plural, em português: `/v1/agendamentos`, `/v1/assinaturas/{id}/renovacao`.
- Ações que não são CRUD viram sub-recurso com `POST`: `POST /v1/agendamentos/{id}/cancelamento`, `POST /v1/barbeiros/{id}/realocacao` (com `GET .../realocacao/previa`).
- JSON em camelCase; datas e horas como em [ARQUITETURA 4](../ARQUITETURA.md#tempo-adr-0004); dinheiro como string.
- Listas paginadas: `?pagina=0&tamanho=20` (máx. 100) → `{ "itens": [...], "pagina": 0, "tamanho": 20, "total": 134 }`.
- `POST` que cria devolve `201` com o recurso.
- **`Idempotency-Key`** (UUID, opcional) em `POST /v1/agendamentos`, `POST /v1/agendamentos/{id}/pagamentos`, `POST /v1/assinaturas` e `POST /v1/assinaturas/{id}/renovacao` ([ADR-0012](../adr/0012-idempotencia.md)):
  - O caso de uso chama `Idempotencia.executar(usuarioId, chave, operacao, hashCorpo, () -> ...)` dentro da própria transação; a tabela `chave_idempotencia` guarda só o `recurso_id`.
  - Repetição com o mesmo corpo em até 24 h → `201` com o recurso relido. Outro corpo → `422 CHAVE_IDEMPOTENCIA_REUTILIZADA`.
  - Sem o header, a proteção é a de sempre: a sobreposição da conta, os índices únicos e o botão desabilitado no front.
- **Transições** (`POST .../cancelamento`, `PATCH .../status`) são idempotentes por natureza: repetir devolve `200` com o estado atual.
- **Renovação** recebe `numeroCiclo` no corpo; ciclo já existente → `200` com ele.
- **Confirmação de realocação** (e de bloqueio, jornada e inativação com agenda futura) recebe `idsPrevia` como parâmetro de query (a jornada tem corpo em array; P36); lista recalculada diferente → `422 CONFIRMACAO_NECESSARIA` com `afetados` no Problem Details.
- Toda rota tem `@Operation` e `@ApiResponse` dos erros possíveis: o OpenAPI é o contrato dos fronts.
- Records de pedido e resposta têm **nome simples único** em toda a API: o springdoc nomeia o schema pelo nome simples, e dois records iguais viram um schema só (um some do contrato). O `ArquiteturaTest` garante.

## Erros
- Exceções de negócio estendem `RegraNegocioException(codigo, mensagem)` ou `ConflitoException(codigo, mensagem)`; um `@RestControllerAdvice` em `compartilhado` converte para `ProblemDetail` com `codigo`.
- Mensagem técnica no log, mensagem ao usuário pelo `codigo` no front. Nunca devolver stack trace nem SQL.
- Catálogo inicial (cresce junto com o código, listado no OpenAPI):

| Código | HTTP | Quando |
|---|---|---|
| `VALIDACAO` | 400 | Campo inválido (com `erros[]` por campo) |
| `NAO_AUTENTICADO` | 401 | Sem sessão ou token de acesso vencido (filtro de segurança) |
| `CREDENCIAIS_INVALIDAS` | 401 | Login recusado; a mesma resposta para telefone inexistente, senha errada, inativo, sem senha ou anonimizado |
| `SESSAO_INVALIDA` | 401 | Renovação recusada (token vencido, revogado, reutilizado depois de 30 s ou de outro canal) |
| `SEM_PERMISSAO` | 403 | Perfil não autorizado |
| `NAO_ENCONTRADO` | 404 | Inexistente ou de outro cliente |
| `HORARIO_INDISPONIVEL` | 409 | Sobreposição do barbeiro, fora da jornada ou bloqueio |
| `AGENDAMENTO_SOBREPOSTO_CONTA` | 409 | A conta já tem agendamento no horário |
| `SALDO_INSUFICIENTE` | 409 | Crédito esgotado no ciclo |
| `LIMITE_AGENDAMENTOS_FUTUROS` | 409 | Máximo de agendamentos futuros do plano |
| `AVULSO_SO_NO_PAINEL` | 422 | Pedido de avulso fora do painel (P38) |
| `ASSINATURA_ATIVA_EXISTENTE` | 409 | Cliente já tem assinatura ativa |
| `PAGAMENTO_JA_REGISTRADO` | 409 | Já existe pagamento válido (também ao mudar o desconto de atendimento pago, P39) |
| `PAGAMENTO_VALIDO` | 409 | Cancelar ou marcar falta em atendimento com pagamento válido; anule antes (P39) |
| `PAGAMENTO_ANULADO` | 409 | Corrigir pagamento anulado (P39) |
| `STATUS_SEM_PAGAMENTO` | 422 | Pagamento ou desconto em atendimento cancelado ou com falta (P39) |
| `SEM_VALOR_DEVIDO` | 422 | Atendimento sem valor a cobrar (coberto ou com desconto total), também na correção (P39) |
| `ANULACAO_DE_CICLO_INDISPONIVEL` | 422 | Anular pagamento de ciclo de assinatura (P39) |
| `CICLO_DIVERGENTE` | 409 | `numeroCiclo` da renovação não é o próximo ciclo |
| `CANCELAMENTO_AGENDADO` | 422 | Renovar assinatura com cancelamento agendado (P37) |
| `PLANO_INDISPONIVEL` | 422 | Contratar plano inativo ou inexistente (P37) |
| `CONFIRMACAO_NECESSARIA` | 422 | Encaixe exige confirmar o aviso (traz `avisos`: `FORA_DA_JORNADA`, `HORARIO_BLOQUEADO`), ou a prévia mudou (traz `afetados`) |
| `CHAVE_IDEMPOTENCIA_REUTILIZADA` | 422 | `Idempotency-Key` já usada com outro corpo |
| `ANTECEDENCIA_INSUFICIENTE` | 422 | Menos de 1 h de antecedência (app e painel; o encaixe ignora, P34) |
| `BARBEIRO_INDISPONIVEL` | 422 | Barbeiro inativo, de outra unidade ou que não faz algum dos serviços (P34) |
| `FORA_DO_HORIZONTE` | 422 | Data no passado ou depois de hoje + 1 mês (P34) |
| `STATUS_INVALIDO` | 422 | Transição não permitida: status final ou origem errada (P35) |
| `ANTES_DO_INICIO` | 422 | Concluir, não compareceu ou registrar pagamento antes do início do horário (P35, P39) |
| `JA_COMECOU` | 422 | Cliente cancelando pelo app depois do início (P35) |
| `ENCAIXE_SO_NO_PAINEL` | 422 | Encaixe pedido fora do painel (P35) |
| `FORA_DO_FUNCIONAMENTO` | 422 | Encaixe fora do funcionamento da unidade (P35) |
| `HORARIOS_SOBREPOSTOS` | 422 (409 na corrida) | Intervalos do mesmo dia sobrepostos no funcionamento ou na jornada (P33) |
| `UNIDADE_COM_BARBEIROS` | 409 | Inativar unidade com barbeiro ativo alocado (P33) |
| `UNIDADE_INATIVA` | 422 | Criar, realocar ou reativar barbeiro em unidade inativa (P33) |
| `SERVICO_INATIVO` | 422 | Serviço inativo na lista de serviços do barbeiro (P33) |
| `BARBEIRO_INATIVO` | 422 | Alterar barbeiro inativo (jornada, serviços, realocação, bloqueio) (P33) |
| `CONTA_DESATIVADA` | 409 | Telefone do barbeiro é de uma conta desativada (P33) |
| `JA_E_BARBEIRO` | 409 | Telefone já é de um barbeiro (P33) |
| `TELEFONE_EM_USO` | 409 | Conta criada ao mesmo tempo para o mesmo telefone por outro caminho (corrida; ADR-0018) |
| `BLOQUEIO_ENCERRADO` | 422 | Criar ou apagar bloqueio que já terminou (P33) |
| `LIMITE_TENTATIVAS` | 429 | Limite de login ou de confirmação de código atingido (IP, telefone ou verificações simultâneas); vem com `Retry-After` (P31, P32) |
| `LIMITE_ENVIO` | 429 | Limite de SMS atingido (IP ou número); vem com `Retry-After` (P19, ADR-0017) |
| `CODIGO_INVALIDO` | 422 | Código SMS errado, vencido, já usado ou sem tentativas; sempre a mesma mensagem (ADR-0017) |
| `TERMOS_DESATUALIZADOS` | 422 | Cadastro com versão dos termos diferente da atual (`GET /v1/config/termos`, P32) |
| `ENVIO_INDISPONIVEL` | 503 | SMS desligado (sem provedor) ou teto diário atingido (P32) |

## Segurança no código
- `@PreAuthorize("hasRole('ADMIN')")` no caso de uso (não só no controller) para contratação, renovação e cancelamento de assinatura.
- Rotas `/v1/me/**` usam o id do token (`UsuarioAutenticado`); nunca aceitam `clienteId` do corpo.
- Teste de autorização obrigatório para cada rota nova: perfil errado → 403; objeto de outro cliente → 404.

## Logs
- SLF4J com placeholders; nível INFO para eventos de negócio (`agendamento criado id={}`), WARN para regra recusada inesperada, ERROR só para falha que exige ação.
- Só ids. Proibido: telefone, nome, código SMS, token, senha, corpo de requisição. Um teste varre o log dos testes de integração procurando padrões de telefone e token.

## Configuração
- `application.yml` com valores padrão seguros; `application-local.yml` para desenvolvimento; segredos só por variável de ambiente (`BLADEFLOW_JWT_CHAVE_PRIVADA`, `SPRING_DATASOURCE_PASSWORD`...).
- `spring-boot-docker-compose` sobe o PostgreSQL local automaticamente a partir do `compose.yaml` da raiz.
