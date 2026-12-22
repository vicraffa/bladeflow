# 0032 — Pasta `shared/` e `index.ts` público das telas do painel

**Status:** Aceito · **Data:** 2026-12-22

## Contexto
Com o painel v1 pronto, várias peças se repetiam entre telas ou eram importadas de dentro de outra tela:
- **Componentes visuais genéricos** (barra da lista, carregando, vazio, paginação, seção, situação) viviam numa tela e eram usados por outras.
- **Consultas comuns** (sessão do usuário, unidades, serviços, barbeiros, agendamento) moravam numa tela qualquer. Outras telas importavam os arquivos internos dela.
- **Dependências circulares:** Agenda ↔ Pagamento e Agenda ↔ Pendências.
- **Nenhuma barreira:** qualquer tela podia importar qualquer arquivo de outra, sem fronteira clara entre o que é público e o que é interno. Na API, os módulos do Spring Modulith já têm essa fronteira ([ADR-0001](0001-monolito-modular.md)).

## Decisão
- **`painel/src/shared/`** guarda o que é **genérico** e usado por 2 ou mais telas:
  - `shared/views/`: `BarraDaLista`, `ListaCarregando`, `ListaVazia`, `Paginacao` (em `Listas.tsx`), `Secao`, `Situacao`;
  - `shared/model/`: `sessao.ts` (`useMe`, `useSair`, `sessaoKeys`), `catalogo.ts` (`useUnidades`, `useServicos`, `useBarbeiros`, `cadastrosKeys`) e `agendamento.ts` (`Agendamento`, `agendaKeys`, `useAgendamento`);
  - `shared/textos.ts`: os textos dessas peças.
- `shared/` não importa nada de `features/`.
- **Blocos de negócio ficam na tela de origem.** São eles o pagamento, a correção de status, as ações da assinatura, o dia da agenda e as visões de relatório. A tela os expõe num **`index.ts` público**; o resto da pasta é interno.
  - Hoje têm `index.ts`: `agenda`, `pagamento`, `assinaturas` e `relatorios`.
  - Uma tela nova que precisar de algo de outra acrescenta o export no `index.ts` dela.
- **Funções puras de data** que não dependem da tela, como `somarDias`, vão para `pacotes/dominio`.
- **Direção das dependências:**
  - pagamento e relatórios não dependem de outras telas;
  - agenda → pagamento;
  - pendências → agenda, pagamento;
  - assinaturas → pagamento;
  - clientes → agenda, assinaturas, pagamento;
  - minha-agenda → agenda, pagamento;
  - meu-faturamento → relatórios.

  Ciclos entre telas são proibidos.
- **Barreira no ESLint** (`@bladeflow/config-eslint/mvvm`), em `features/**`, exceto `features/previa`:
  - é erro importar `@/features/<tela>/<arquivo>`; só vale `@/features/<tela>`;
  - é erro o import relativo que sai da pasta da tela: `../../` a partir de uma camada (`views/`, `model/`, `viewmodels/`, `paginas/`) e `../` a partir da raiz da tela;
  - em `views/**`, também é erro importar hooks (`use*`) de `@/features/*`, como já vale para o model ([ADR-0020](0020-mvvm-nos-fronts.md));
  - o `import()` dinâmico segue as mesmas regras. O `no-restricted-imports` não olha `import()`, por isso essa parte usa o `no-restricted-syntax`.
- Em `shared/**`, é erro importar de qualquer tela, por `@/features`, por caminho relativo até `features/` ou por `import()`. Em `shared/views/`, também valem as regras de View do ADR-0020.
- `app/` (rotas e layout) fica fora da barreira, porque monta as páginas de todas as telas.
- **Antes de criar** um componente, um hook ou uma função, procure em `shared/`, nos `index.ts` das telas e em `pacotes/dominio`. Só crie se nada servir.

## Alternativas consideradas
- **Tudo em `shared/`:** inclusive os blocos de negócio. `shared/` viraria uma segunda tela sem dono e perderia o sentido de genérico.
- **Sem `index.ts`, só a pasta `shared/`:** os blocos de negócio continuariam importados pelo caminho interno, sem fronteira.
- **Um pacote por tela no workspace pnpm:** a fronteira seria mais forte, mas com muito mais configuração para um único front.
- **Plugin de fronteiras (`eslint-plugin-boundaries`, `import/no-restricted-paths`):** é mais expressivo, porém é uma dependência a mais. O `no-restricted-imports` que já usamos cobre os casos.

## Consequências
- **Fronteira explícita:** mexer no interior de uma tela não quebra as outras. O que é público fica visível no `index.ts`.
- **Reuso visível:** quem cria uma tela nova sabe onde procurar antes de duplicar.
- **Custo:** um export a mais no `index.ts` quando outra tela precisa de algo novo.
- **Limites da regra:**
  - O `import()` só é conferido quando o caminho vem entre aspas simples ou duplas. Um caminho entre crases (template) ou montado numa variável passa sem conferência.
  - Ela confere o texto do import, não o arquivo de destino. Um caminho relativo dentro da mesma tela que suba dois níveis a partir de uma subpasta de camada também é barrado; nesse caso, use `@/features/<tela>` ou reorganize. A estrutura hoje tem só um nível de camada.
- `features/previa` continua fora da regra, porque é a vitrine de design que monta Views de todas as telas.
