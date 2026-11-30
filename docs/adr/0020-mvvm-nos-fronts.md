# 0020 — MVVM leve com hooks nos fronts (painel e app)

**Status:** Aceito · **Data:** 2026-11-29

## Contexto
As telas do painel juntam várias consultas, mutações, formulários e um mapa de erros por `codigo`. Quando tudo isso fica dentro do componente, ele fica difícil de testar e de comparar com o design. O app vai ter o mesmo problema. Também foi preciso decidir como construir as telas com design aprovado que ainda não têm API (agenda, pagamento, pendências).

## Decisão
- **Três camadas por feature** (`features/<feature>/{model,viewmodels,views}/` mais `textos.ts`):

  | Camada | O que é |
  |---|---|
  | **Model** | O `api-client` (tipos gerados), um hook do TanStack Query por operação, e o `pacotes/dominio` |
  | **ViewModel** | Um hook por tela, painel ou diálogo (`useXxxVM`), **sem JSX**. Junta queries, mutations, o formulário (react-hook-form + zod), o estado da tela e o mapa de erros |
  | **View** | Componente só de apresentação: recebe por props o que o ViewModel devolve e renderiza |

- **Barreira no ESLint** (`@bladeflow/config-eslint/mvvm`): em `**/views/**` é erro importar `@bladeflow/api-client`, `openapi-fetch`, `@tanstack/react-query`, `@/lib/api` ou o `model` da feature. Tipos do model são permitidos.
- **Tela trivial** (uma lista sem ação) pode ligar a View direto na query, sem ViewModel.
- **Testes:** o ViewModel com `renderHook` e MSW; a View só com props.
- **Telas sem API ainda** viram Views com tipos de interface (o que a tela mostra), nunca tipos de resposta da API. O ViewModel e o model entram no PR de cada rota.

## Alternativas consideradas
- **Componentes com tudo dentro:** mais rápido no começo, mas o teste de tela vira teste de rede e o design não pode ser revisado com dados de exemplo.
- **Estado global (Redux, Zustand) como ViewModel:** o estado do servidor já fica com o TanStack Query, e o resto é local de cada tela.
- **Container/presentational sem barreira no lint:** a separação se perde aos poucos.

## Consequências
- A View de uma tela sem API pode ser feita e aprovada antes da API, como foi com a agenda.
- O mesmo padrão vale para o app (Expo), com o mesmo pacote de lint.
- Uma camada a mais de arquivos por tela. A exceção da tela trivial evita esse custo onde ele não se paga.
