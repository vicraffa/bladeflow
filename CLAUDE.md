# BladeFlow: sistema da barbearia

Painel web de gestão + app do cliente + API, para uma barbearia com múltiplas unidades. Pagamentos só presenciais. Fase atual: projeto pessoal, sem cliente (P08).

## Estrutura do repositório

```
bladeflow/
├── CLAUDE.md               instruções para o Claude (este arquivo)
├── README.md               visão geral para pessoas
├── docs/
│   ├── SPEC.md             regras de negócio: fonte da verdade
│   ├── ARQUITETURA.md      visão técnica, módulos, decisões transversais, infra
│   ├── painel-v1.md        rotas, menus por perfil, telas e rodadas de design do painel
│   ├── padroes/            api, banco, frontend, design, testes, git-e-ci, infra
│   ├── adr/                decisões técnicas (por quê)
│   └── pendencias/         histórico das decisões de negócio (Pxx)
├── api/                    Java 21 + Spring Boot 4.2 + Maven (ver api/README.md)
├── painel/                 React + Vite + shadcn/ui
├── app/                    Expo + Expo Router + NativeWind (ver app/README.md)
├── pacotes/                api-client (openapi.json exportado, cliente TS gerado e erros da API), dominio, config-eslint
├── compose.yaml            PostgreSQL 18 para desenvolvimento local
└── infra/                  OpenTofu + Docker Compose, VPS Hostinger São Paulo (a criar)
```

## Antes de implementar

- Regras de negócio: `docs/SPEC.md`. Como construir: `docs/ARQUITETURA.md` e o arquivo de `docs/padroes/` da área.
- Itens marcados **[PENDENTE Pxx]** não estão decididos. Não invente a regra: pergunte, ou, se a tarefa exigir, use a proposta do arquivo da pendência e registre a escolha nele.
- Decisão de negócio nova ou alterada: atualize a SPEC (com o histórico de versões), o arquivo da pendência e o índice `docs/pendencias/README.md`.
- Decisão técnica nova ou alterada: novo ADR em `docs/adr/` (nunca reescreva um ADR aceito; substitua-o) e ajuste os padrões afetados.
- Toda etapa nova (funcionalidade, correção, mudança de CI, infra ou processo) atualiza, no mesmo PR, a documentação que ela afeta: este `CLAUDE.md`, os `README.md` (raiz e subprojetos) e `docs/`. Se nenhuma documentação muda, diga isso na descrição do PR.

## Regras que não podem ser quebradas

- Nenhuma sobreposição de agendamentos ativos por barbeiro nem por conta, nem parcial: `SELECT ... FOR UPDATE` nas linhas do cliente e dos barbeiros (nessa ordem, barbeiros por id crescente) dentro da transação, com restrição de exclusão (`EXCLUDE USING gist`) como garantia final no banco (SPEC 6.2, ADR-0011).
- Consumo de crédito só por `UPDATE` condicional.
- Toda transição de estado é `UPDATE ... WHERE status = <esperado>`: efeitos (crédito, auditoria, evento) só se 1 linha mudar; repetição devolve o estado atual, sem erro e sem efeito (SPEC 6.3, ADR-0012).
- "No máximo um" (assinatura ativa, pagamento válido, telefone) garantido por índice único parcial (`UNIQUE ... WHERE`).
- Ciclos de assinatura são `[inicio, fim)`, calculados a partir de `assinatura.data_base` (SPEC 4.4).
- Contratação, renovação e cancelamento de assinatura: somente ADMIN, checado no caso de uso.
- Autorização por objeto: cliente só acessa os próprios dados (rotas `/v1/me`); recurso de outro cliente responde 404.
- Nenhuma regra depende de job ter rodado (validação e contratação usam as datas do ciclo).
- Instantes em UTC, datas civis e horas de parede em São Paulo; hora sempre de `Clock` injetado (ADR-0004).
- Dinheiro em `BigDecimal`/`NUMERIC(10,2)`, string no JSON.
- Pagamento nunca é apagado: correção é auditada, lançamento errado é anulado.
- Sem dado pessoal no texto de push, em logs ou nos snapshots de auditoria.
- Alterações de agenda, assinatura e pagamento geram registro em `auditoria` na mesma transação.

## Convenções

- Domínio em português sem acento (`Agendamento`, `cancelar()`), termos técnicos em inglês (`AgendamentoController`). Textos de interface em português do Brasil.
- Migrations Flyway `V<n>__descricao.sql`; nunca editar uma já aplicada.
- API em `/v1`; erros em Problem Details com `codigo`; OpenAPI exportado para `pacotes/api-client/openapi.json` e versionado.
- Testes obrigatórios: concorrência, crédito, ciclo, autorização, idempotência (ver `docs/padroes/testes.md`). Banco de teste é PostgreSQL real (Testcontainers), nunca H2.
- **Todo bug encontrado ganha um teste de regressão**, seja achado no código, em revisão de PR ou relatado. O teste reproduz o bug e falha antes da correção. Ele entra junto com a correção, no mesmo commit, e fica no conjunto de testes para pegar o bug se ele voltar.
- Conventional Commits (`feat(api/agenda): ...`), branches curtas e PR com CI verde.
- **Não fazer commit sem pedido explícito do usuário.**
