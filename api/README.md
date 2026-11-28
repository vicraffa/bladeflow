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

Fora do perfil local, a documentação fica fechada e tudo o que não é health responde 401 até o login existir (ADR-0013).

## Estrutura
- **`com.bladeflow.<modulo>`:** um pacote por módulo (`identidade`, `cadastro`, `agenda`, `assinatura`, `pagamento`, `notificacao`, `relatorio`, `privacidade`). Dentro dele: `api/`, `aplicacao/`, `dominio/`, `infra/`.
- **`com.bladeflow.compartilhado`:** núcleo comum, com relógio, fuso, dinheiro, erros, segurança, jobs e documentação.
- **`src/main/resources/db/migration`:** migrations Flyway `V<n>__descricao.sql`, nunca editadas depois de aplicadas na nuvem.

## Testes
- `*Test` roda no `./mvnw test`; `*IT` roda no `./mvnw verify`, com o PostgreSQL 18 real do Testcontainers, nunca H2.
- O `OpenApiExportIT` regrava `../pacotes/api-client/openapi.json`. Se o contrato mudar, commite o arquivo: o CI falha quando ele não acompanha o código.
