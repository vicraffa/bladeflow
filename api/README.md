# BladeFlow · API

Monólito modular em Java 21 + Spring Boot 4.2. Regras em [`docs/SPEC.md`](../docs/SPEC.md); arquitetura em [`docs/ARQUITETURA.md`](../docs/ARQUITETURA.md); padrões em [`docs/padroes/api.md`](../docs/padroes/api.md).

## Pré-requisitos
- Java 21. O Maven vem pelo wrapper (`./mvnw`).
- Docker ligado. Ele é usado pelo Testcontainers nos testes e pelo `compose.yaml` da raiz no perfil `local`.

## Comandos (a partir de `api/`)
| O quê | Comando |
|---|---|
| Rodar localmente (sobe o PostgreSQL 18 do `compose.yaml`) | `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` |
| Rodar em outra porta (se a 8080 estiver ocupada) | `./mvnw spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments=--server.port=8081` |
| Formatar antes do commit | `./mvnw spotless:apply` |
| Só testes de unidade, Modulith e ArchUnit | `./mvnw test` |
| Verificação completa (igual ao CI) | `./mvnw verify` |

No perfil `local`:
- **saúde da API:** `/actuator/health` (e `/liveness`, `/readiness`);
- **contrato:** `/v3/api-docs` e `/swagger-ui.html`.

Fora do perfil local, a documentação fica fechada. Sem sessão, tudo o que não é health, login, renovação, cadastro, recuperação ou `/v1/config/termos` responde 401 `NAO_AUTENTICADO`.

## Entrar no perfil local
O banco local começa vazio. Para criar o primeiro ADMIN, defina as variáveis antes de subir. A criação acontece uma vez só, e depois as variáveis são ignoradas:

```bash
export BLADEFLOW_ADMIN_INICIAL_NOME="Seu nome"
export BLADEFLOW_ADMIN_INICIAL_TELEFONE="(11) 99999-0000"
export BLADEFLOW_ADMIN_INICIAL_SENHA="uma-senha-local"   # 8 caracteres ou mais
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Login do painel (cookies) e consulta da conta:

```bash
curl -c cookies.txt -H 'Content-Type: application/json' \
  -d '{"telefone":"11999990000","senha":"uma-senha-local","canal":"PAINEL"}' \
  http://localhost:8080/v1/auth/login
curl -b cookies.txt http://localhost:8080/v1/me
```

Para o app, use `"canal":"APP"`: os tokens vêm no corpo e vão no cabeçalho `Authorization: Bearer`. Em POST, PUT, PATCH e DELETE, o painel devolve o cookie `XSRF-TOKEN` no cabeçalho `X-XSRF-TOKEN`.

## Cadastro pelo app no perfil local
No perfil `local`, o SMS é falso: a mensagem com o código sai no log da API, com o telefone mascarado (`SMS falso para ***-0001: BladeFlow: seu código é 123456...`).

```bash
curl -H 'Content-Type: application/json' \
  -d '{"nome":"Teste","telefone":"11999990001","senha":"senha-segura-1","versaoTermos":"2026-12"}' \
  http://localhost:8080/v1/auth/cadastro
# copie o código do log e confirme: a resposta já traz os tokens do app
curl -H 'Content-Type: application/json' \
  -d '{"telefone":"11999990001","codigo":"123456"}' \
  http://localhost:8080/v1/auth/cadastro/confirmacao
```

Recuperação de senha: `POST /v1/auth/recuperacao` com o telefone, depois `POST /v1/auth/recuperacao/confirmacao` com `telefone`, `codigo`, `novaSenha` e `canal`. Um novo código para o mesmo número só sai depois de 60 s.

## Variáveis de ambiente
| Variável | Onde | Para quê |
|---|---|---|
| `BLADEFLOW_JWT_CHAVE` | nuvem, **obrigatória** | Chave Ed25519 em PKCS#8, Base64. Gere com `openssl genpkey -algorithm ed25519 -outform DER \| base64 -w0` |
| `BLADEFLOW_JWT_KID` | nuvem, **obrigatória** | Identificador da chave (ex.: `2026-12`), para trocar a chave depois |
| `BLADEFLOW_ADMIN_INICIAL_NOME`, `_TELEFONE`, `_SENHA` | primeira subida | Criam o primeiro ADMIN (com ATENDENTE) se não houver nenhum. Incompletas, impedem a subida |
| `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | nuvem | Banco |
| `BLADEFLOW_COOKIES_SEGUROS` | opcional | `true` por padrão; o perfil `local` desliga porque roda em http |
| `BLADEFLOW_SMS_SEGREDO` | nuvem, **obrigatória** | Chave do HMAC dos códigos SMS, com 32 caracteres ou mais. Gere com `openssl rand -base64 32` |
| `BLADEFLOW_SMS_CANAL` | opcional | `desligado` por padrão (cadastro e recuperação respondem 503 até haver provedor); `falso` só em local/test |
| `BLADEFLOW_SMS_TETO` | opcional | SMS por dia (padrão 300); atingido, os envios param até o dia seguinte e cada ADMIN é avisado |
| `BLADEFLOW_TERMOS_VERSAO` | opcional | Versão atual dos termos (padrão `2026-12`); o cadastro só aceita esta |

Nos perfis `local` e `test`, a chave JWT e o segredo do SMS são gerados em memória: as sessões caem e os códigos pendentes deixam de valer quando a API reinicia (ADR-0015, ADR-0017).

## Estrutura
- **`com.bladeflow.<modulo>`:** um pacote por módulo (`identidade`, `cadastro`, `agenda`, `assinatura`, `pagamento`, `notificacao`, `relatorio`, `privacidade`). Dentro dele: `api/`, `aplicacao/`, `dominio/`, `infra/`.
- **`com.bladeflow.compartilhado`:** núcleo comum, com relógio, fuso, dinheiro, erros, segurança, jobs e documentação.
- **`src/main/resources/db/migration`:** migrations Flyway `V<n>__descricao.sql`, nunca editadas depois de aplicadas na nuvem.

## Testes
- `*Test` roda no `./mvnw test`; `*IT` roda no `./mvnw verify`, com o PostgreSQL 18 real do Testcontainers, nunca H2.
- O `OpenApiExportIT` regrava `../pacotes/api-client/openapi.json`. Se o contrato mudar, commite o arquivo: o CI falha quando ele não acompanha o código.
