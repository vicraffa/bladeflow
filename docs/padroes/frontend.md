# Padrões de front-end (painel e app)

Painel (`painel/`) e app (`app/`) compartilham TypeScript, o cliente de API e as convenções. O que é específico de cada um está nas seções próprias.

## Comum
- TypeScript `strict: true`, `noUncheckedIndexedAccess: true`. Sem `any` (ESLint `no-explicit-any` como erro); `unknown` + validação quando o tipo não é conhecido.
- Gerenciador **pnpm** com workspaces na raiz (`painel`, `app`, `pacotes/*`). Versão do Node fixada em `.nvmrc` e `packageManager`.
- ESLint + Prettier (config compartilhada em `pacotes/config-eslint`). O CI (`fronts.yml`) roda `format:check`, `lint`, `typecheck`, `test` e `build` de cada pacote.
- **Idioma**: mesmo da API, ou seja, domínio em português (`Agendamento`, `useAgendamentos`), técnico em inglês (`hooks`, `components`). Textos da interface em português do Brasil, num único lugar por feature (`textos.ts`), prontos para revisão.

### Dados da API
- Cliente gerado em `pacotes/api-client` (`openapi-typescript` + `openapi-fetch`), a partir de `pacotes/api-client/openapi.json`, que é exportado pela API e versionado. Os tipos são gerados no `install`, `typecheck`, `test` e `build`, e não vão para o git. Nunca escrever tipo de resposta à mão.
- Toda leitura e escrita passa por **TanStack Query**: um hook por operação (`useAgendamentosDoDia`, `useCancelarAgendamento`), dentro da feature. Chaves de query centralizadas por feature (`agendaKeys.dia(unidadeId, data)`).
- Erros tratados pelo `codigo` do Problem Details (mapa `codigo → mensagem` por feature); fallback genérico "Não foi possível concluir. Tente de novo."
- Após mutação, invalidar as queries afetadas; sem atualização otimista em agenda, saldo e pagamento (a fonte da verdade é a API).

### Formulários
- react-hook-form + zod. O schema zod espelha as validações da API para dar feedback imediato, mas a API é quem decide.
- Botão de envio desabilitado enquanto a mutação está pendente.
- **`Idempotency-Key`** nos 4 formulários de criação (agendamento, pagamento, contratação, renovação): um UUID (`crypto.randomUUID()`) gerado quando o formulário é aberto e mantido nas novas tentativas do mesmo envio; um envio novo (outro horário, outro valor) gera outra chave. Na renovação, o formulário envia também o `numeroCiclo` exibido.
- Na confirmação de realocação e de mudanças com agenda futura, o painel envia os `idsPrevia`; diante de `CONFIRMACAO_NECESSARIA`, mostra a lista nova e pede uma nova confirmação.

### Sessão
- **Refresh em voo único** ([ADR-0013](../adr/0013-autenticacao.md)): o cliente de API mantém uma única promise de renovação; toda requisição que recebe 401 espera por ela e repete uma vez. No painel, `navigator.locks.request('bladeflow-refresh', ...)` coordena as abas. Se a renovação falhar, a sessão termina e o usuário volta ao login.

### Datas e dinheiro
- Utilitários únicos em `pacotes/dominio` (TypeScript puro): `formatarDataHora(iso)`, `formatarDinheiro("59.90")`, `hojeEmSaoPaulo()`. Sempre fuso `America/Sao_Paulo` (`@date-fns/tz`), nunca o fuso do aparelho.
- Dinheiro chega como string e só é convertido para exibição; contas de dinheiro não são feitas no front.
  - Exceção só de exibição: `emCentavos` e `deCentavos` (`pacotes/dominio`) somam em centavos inteiros, sem ponto flutuante, o "Total recebido" (valor devido + gorjeta) e conferem o desconto antes de enviar. O valor cobrado é sempre o da API, que confere de novo.

### Testes
- Vitest (painel) e Jest com `jest-expo` (app) + Testing Library. Testar comportamento visível, não implementação. No app, as telas são testadas pelas rotas reais (`renderRouter` do `expo-router/testing-library`) com o MSW ([ADR-0033](../adr/0033-app-implementacao.md)). O `jest.setup.ts` do app carrega as telas antes dos testes, para o primeiro teste de cada arquivo não pagar a transformação, e tira a espera entre as novas tentativas do TanStack Query.
- Mock de rede com MSW, usando os tipos do cliente gerado.
- ViewModel com `renderHook` e MSW; View só com props ([ADR-0020](../adr/0020-mvvm-nos-fronts.md)).
- **E2E do painel** com `@playwright/test` em `painel/e2e` (`pnpm --filter painel e2e`): navegador real contra a API local num PostgreSQL só do E2E (porta 5433), nunca no banco do `compose.yaml` ([ADR-0019](../adr/0019-painel-implementacao.md)).

### Arquitetura das telas: MVVM leve com hooks ([ADR-0020](../adr/0020-mvvm-nos-fronts.md))
- **Model:** `api-client`, um hook do TanStack Query por operação e `pacotes/dominio`.
- **ViewModel:** um hook por tela, painel ou diálogo (`useXxxVM`), sem JSX.
- **View:** só apresentação, por props. O ESLint (`@bladeflow/config-eslint/mvvm`) barra a API, o TanStack Query e o model dentro de `views/`.
- Tela trivial (lista sem ação) pode ligar a View direto na query.

### Reuso entre telas ([ADR-0032](../adr/0032-pasta-shared-e-index-das-telas.md))
- **Antes de criar** um componente, um hook ou uma função, procure em `src/shared/`, nos `index.ts` das telas e em `pacotes/dominio`. Só crie se nada servir.
- **Genérico usado por 2 ou mais telas** vai para `src/shared/`:
  - `views/`: `AbasDeNavegacao`, `BarraDaLista`, `ListaCarregando`, `ListaVazia`, `Paginacao`, `Secao`, `Situacao`;
  - `model/`: `sessao`, `catalogo`, `agendamento`;
  - `textos.ts`.

  `shared/` não importa de `features/`.
- **Bloco de negócio** (pagamento, correção de status, ações da assinatura, dia da agenda, visões de relatório) fica na tela de origem e sai pelo **`index.ts` público** dela. Outra tela importa só de `@/features/<tela>`. Se faltar algo, acrescente o export no `index.ts`.
- **Sem ciclos entre telas.** Confira a direção das dependências no ADR-0032 antes de importar de outra tela.
- O ESLint barra em `features/**`, exceto `previa`:
  - `@/features/<tela>/<arquivo>`;
  - o import relativo que sai da pasta da tela (`../../` numa camada, `../` na raiz da tela);
  - em `views/`, hooks `use*` vindos de outra tela;
  - o `import()` dinâmico que quebra qualquer uma dessas regras.

  Em `shared/`, o ESLint barra qualquer import de tela.

## Painel (`painel/`)
- Rotas, menus por perfil, telas e decisões de design: [`painel-v1.md`](../painel-v1.md). Tokens, ícones e componentes: [`design.md`](design.md).
- React + Vite + React Router em modo biblioteca (`createBrowserRouter`). Em desenvolvimento, o proxy do Vite manda `/v1` para a API, na mesma origem, como o Caddy em produção ([ADR-0019](../adr/0019-painel-implementacao.md)). Componentes **shadcn/ui** em `src/components/ui` (gerados pela CLI e então nossos); Tailwind para estilo, sem CSS solto.
- Estrutura por feature:
  ```
  src/
  ├── app/            rotas, layout, providers (QueryClient, auth)
  ├── components/ui/  shadcn/ui
  ├── features/
  │   ├── agenda/     model/, viewmodels/, views/, paginas/, textos.ts, index.ts (público)
  │   ├── equipe/     viewmodels/, views/, paginas/, textos.ts, index.ts (público)
  │   ├── assinaturas/
  │   └── ...
  ├── shared/         views/, model/, textos.ts: o genérico de 2 ou mais telas (ADR-0032)
  └── lib/            api (instância do cliente), auth, utilitários
  ```
- Responsivo de verdade (SPEC 3.1): a tela de controle de agendamentos funciona em 360 px de largura.
- Autorização na interface só esconde o que o perfil não pode; a proteção real é a API. Rotas por perfil (`ADMIN`, `ATENDENTE`, `BARBEIRO`).
- Sessão por cookie `httpOnly`: o painel nunca lê token; envia o cabeçalho CSRF lido do cookie não-httpOnly `XSRF-TOKEN`.
- Acessibilidade: componentes Radix (via shadcn), foco visível, contraste AA, todos os campos com `label`.

## App (`app/`)
- Expo (SDK atual) com **Expo Router** (rotas por arquivo em `app/`), EAS Build. Estilo com **NativeWind** (Tailwind), para os mesmos tokens visuais do painel.
- Estrutura ([ADR-0033](../adr/0033-app-implementacao.md)):
  ```
  app/                rotas (Expo Router): (auth)/ (entrar, cadastro, recuperacao), (cliente)/
  src/
  ├── features/       conta, agendamento, assinatura, notificacoes: model/, viewmodels/, views/, textos.ts, index.ts (público)
  ├── components/     genéricos das telas (Tela, Campo, Botao, Aviso, Opcao, Pilula, Avatar, Linha...)
  ├── lib/            api, sessão (SecureStore e renovação), config, useAgora
  └── testes/         MSW e utilitários de teste
  ```
- Rotas finas: cada arquivo de `app/` só liga a View ao ViewModel da feature, importando de `@/features/<feature>`.
- O layout raiz escolhe a área pela sessão com `Stack.Protected`: `(auth)` sem sessão, `(cliente)` com sessão.
- Erros da API pelos mesmos utilitários do painel (`textoDoErro`, `errosDeCampo`, `exigir`), que ficam em `@bladeflow/api-client`.
- `Idempotency-Key` com o `randomUUID` do `expo-crypto` (o React Native não tem `crypto.randomUUID`).
- Somas de preço só para exibir (`somaDaParteAvulsa`, `menorValor`) o horizonte da reserva (`somarMeses`) e as `iniciais` do avatar ficam em `pacotes/dominio`, usados pelo painel e pelo app.
- O que a tela decide pela hora (o dia de hoje, o prazo de cancelamento) vem do `useAgora`/`useHojeEmSaoPaulo` de `src/lib/useAgora.ts`, que se atualiza a cada minuto e na volta do app para a frente. Nunca `Date.now()` direto no render (a regra `react-hooks/purity` do lint recusa).
- Tokens só no `expo-secure-store`; nunca em AsyncStorage. Um 401 dispara uma renovação em voo único com o `tokenRenovacao` no corpo; renovação recusada encerra a sessão, falha de rede não.
- Push com `expo-notifications`; o token do aparelho é enviado à API após o login e removido no logout.
- Ao abrir, consulta `GET /v1/config/versao-minima` antes de qualquer outra tela (SPEC 3.2). Ainda não feito: a rota não existe na API.
- OTA (EAS Update) só para correções de JavaScript, liberado só pelo dev (P22). Mudança nativa = novo build.
- Testes em aparelho com builds de desenvolvimento do EAS; fora das lojas na fase pessoal (P08).
