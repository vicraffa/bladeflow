# 0033 — App do cliente: base no monorepo, sessão por token, rotas protegidas e testes com Jest

**Status:** Aceito · **Data:** 2026-12-23

> Detalha o [ADR-0008](0008-frontends-e-monorepo.md) e o [ADR-0013](0013-autenticacao.md) para o app, como o [ADR-0019](0019-painel-implementacao.md) fez para o painel.

## Contexto
A primeira entrega do app (`app/`) traz a base no monorepo e a conta do cliente: entrar, criar conta com o código SMS e o aceite dos termos, recuperar a senha e sair (SPEC 3.2, P32). Na implementação foi preciso fixar:
- as versões;
- como a sessão por token funciona no aparelho;
- como as rotas trocam entre a área de acesso e a do cliente;
- como testar as telas com o roteador e o MSW;
- o que o CI confere do app.

## Decisão
- **Workspace `app`** no `pnpm-workspace.yaml`, com versões fixas (sem `^`), as de 23/12/2026:
  - Expo SDK 58 (`expo` 58.1), React Native 0.88, React 19.3.0 (a do SDK), Expo Router 58.1;
  - NativeWind 4.2 com Tailwind 3.4 (o NativeWind 4 só funciona com o Tailwind 3; o painel segue no 4). Os tokens do `tailwind.config.js` são os do [`design.md`](../padroes/design.md);
  - TanStack Query, react-hook-form, zod e MSW nas mesmas versões do painel; TypeScript 5.9.3, como no resto do monorepo;
  - Jest 30 com `jest-expo` 58 e `@testing-library/react-native` 14.
  - `react-native-css-interop` entra direto nas dependências: com o pnpm isolado, o Metro não acha o runtime de JSX do NativeWind.
  - Nenhum script de instalação roda: o `@parcel/watcher` (do Metro) fica marcado como `false` em `allowBuilds`, porque já traz o binário pronto.
- **Erros da API compartilhados:** `ErroDaApi`, `exigir`, `textoDoErro` e `errosDeCampo` saem do painel para `pacotes/api-client/src/erros.ts` (com zod), para o app usar os mesmos ([ADR-0032](0032-pasta-shared-e-index-das-telas.md): reuso antes de criar). O `painel/src/lib/erros.ts` reexporta, e as telas do painel não mudam.
- **Sessão no app** (`app/src/lib/sessao.ts` e `transporte.ts`):
  - login, confirmação do cadastro e redefinição de senha usam o canal `APP`, e os tokens vêm no corpo;
  - os tokens ficam em memória para cada requisição e são gravados no `expo-secure-store` (nunca no AsyncStorage); na web, que só existe para o build de conferência e as imagens das telas, ficam só em memória;
  - toda requisição leva `Authorization: Bearer`. Um 401 fora das rotas de `/v1/auth` dispara **uma** renovação (voo único) com o `tokenRenovacao` no corpo, e a requisição é repetida uma vez;
  - renovação recusada (401) encerra a sessão. Falha de rede na renovação não encerra, para o app voltar a funcionar quando a conexão voltar;
  - sair chama `POST /v1/auth/logout` e apaga os tokens do aparelho mesmo se a API não responder.
- **Rotas por sessão:** o layout raiz lê a sessão guardada (com a splash aberta) e usa `Stack.Protected` do Expo Router: `(auth)` (`entrar`, `cadastro`, `recuperacao`) só sem sessão e `(cliente)` só com. Iniciar ou encerrar a sessão troca de área sem navegação manual, e sair limpa o cache do TanStack Query.
- **Estrutura** como em [`padroes/frontend.md`](../padroes/frontend.md): rotas finas em `app/`, telas em `src/features/<feature>/` com o MVVM do [ADR-0020](0020-mvvm-nos-fronts.md) e o `index.ts` público, componentes genéricos em `src/components/` e transporte em `src/lib/`. As regras de lint do `@bladeflow/config-eslint/mvvm` valem no app.
- **Testes:**
  - as telas são testadas pelas rotas reais, com o `renderRouter` do `expo-router/testing-library` e o MSW;
  - o `renderRouter` liga os timers falsos do Jest. O `jest.config.js` deixa `nextTick`, `setImmediate` e `queueMicrotask` reais, porque o fetch do Node (que o MSW intercepta) depende deles; as buscas da Testing Library avançam o resto;
  - o polyfill de fetch do React Native é trocado pelo fetch do Node (`jest.ambiente.js` guarda o original, e o `jest.setup.ts` o devolve), e o SecureStore vira um mapa em memória;
  - as ações das telas devolvem `void` (o ViewModel não devolve a promessa do envio), para o `fireEvent` não esperar a rede dentro do `act`.
- **CI:** o `fronts.yml` já cobria `app/**`. O `build` do app é o `expo export --platform web`, que confere que o bundle fecha sem precisar de SDK nativo.

## Alternativas consideradas
- **NativeWind 5 (Tailwind 4):** alinharia com o painel, mas ainda é versão candidata.
- **Tokens no AsyncStorage ou só em memória:** o primeiro é proibido pelo padrão; o segundo obrigaria a entrar de novo a cada abertura do app.
- **Redirecionar em cada layout com `<Redirect>`:** funciona, mas duplica a regra; o `Stack.Protected` deixa a escolha num lugar só.
- **Testar só os ViewModels com `renderHook`:** cobre menos que as rotas reais, que mostram a troca de área ao entrar e ao sair.
- **Copiar os erros para o app:** duas cópias do mesmo código de Problem Details tenderiam a divergir.

## Consequências
- O app só funciona de ponta a ponta com um provedor de SMS para o cadastro e a recuperação ([ADR-0017](0017-cadastro-e-codigo-sms.md)); quem tem senha já entra. Em desenvolvimento, o canal falso escreve o código no log da API.
- **Ainda não feito, para os próximos PRs:** a verificação de versão mínima (`GET /v1/config/versao-minima`, SPEC 3.2), que ainda não existe na API; a fonte Inter (o app usa a fonte do sistema); o link para o texto dos termos e da política, que ainda não têm URL pública (SPEC 8); push e área de notificações (módulo `notificacao`); exclusão de conta (módulo `privacidade`); agendamento e saldo da assinatura.
- O TanStack Query do app não repete erro 4xx, como no painel.
