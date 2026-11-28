# Padrões de front-end (painel e app)

Painel (`painel/`) e app (`app/`) compartilham TypeScript, o cliente de API e as convenções. O que é específico de cada um está nas seções próprias.

## Comum
- TypeScript `strict: true`, `noUncheckedIndexedAccess: true`. Sem `any` (ESLint `no-explicit-any` como erro); `unknown` + validação quando o tipo não é conhecido.
- Gerenciador **pnpm** com workspaces na raiz (`painel`, `app`, `pacotes/*`). Versão do Node fixada em `.nvmrc` e `packageManager`.
- ESLint + Prettier (config compartilhada em `pacotes/config-eslint`). O CI roda `lint`, `typecheck`, `test` e `build` de cada pacote.
- **Idioma**: mesmo da API, ou seja, domínio em português (`Agendamento`, `useAgendamentos`), técnico em inglês (`hooks`, `components`). Textos da interface em português do Brasil, num único lugar por feature (`textos.ts`), prontos para revisão.

### Dados da API
- Cliente gerado em `pacotes/api-client` (`openapi-typescript` + `openapi-fetch`), a partir de `pacotes/api-client/openapi.json`, que é exportado pela API e versionado. Nunca escrever tipo de resposta à mão.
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

### Testes
- Vitest (painel) e Jest com `jest-expo` (app) + Testing Library. Testar comportamento visível, não implementação.
- Mock de rede com MSW, usando os tipos do cliente gerado.

## Painel (`painel/`)
- Rotas, menus por perfil, telas e decisões de design: [`painel-v1.md`](../painel-v1.md). Tokens, ícones e componentes: [`design.md`](design.md).
- React + Vite + React Router. Componentes **shadcn/ui** em `src/components/ui` (gerados pela CLI e então nossos); Tailwind para estilo, sem CSS solto.
- Estrutura por feature:
  ```
  src/
  ├── app/            rotas, layout, providers (QueryClient, auth)
  ├── components/ui/  shadcn/ui
  ├── features/
  │   ├── agenda/     páginas, componentes, hooks, textos.ts
  │   ├── assinaturas/
  │   └── ...
  └── lib/            api (instância do cliente), auth, utilitários
  ```
- Responsivo de verdade (SPEC 3.1): a tela de controle de agendamentos funciona em 360 px de largura.
- Autorização na interface só esconde o que o perfil não pode; a proteção real é a API. Rotas por perfil (`ADMIN`, `ATENDENTE`, `BARBEIRO`).
- Sessão por cookie `httpOnly`: o painel nunca lê token; envia o cabeçalho CSRF lido do cookie não-httpOnly `XSRF-TOKEN`.
- Acessibilidade: componentes Radix (via shadcn), foco visível, contraste AA, todos os campos com `label`.

## App (`app/`)
- Expo (SDK atual) com **Expo Router** (rotas por arquivo em `app/`), EAS Build. Estilo com **NativeWind** (Tailwind), para os mesmos tokens visuais do painel.
- Estrutura:
  ```
  app/                rotas (Expo Router): (auth)/, (cliente)/
  src/
  ├── features/       agendamento, assinatura, notificacoes, conta
  ├── components/
  └── lib/            api, sessão (SecureStore), push
  ```
- Tokens só no `expo-secure-store`; nunca em AsyncStorage.
- Push com `expo-notifications`; o token do aparelho é enviado à API após o login e removido no logout.
- Ao abrir, consulta `GET /v1/config/versao-minima` antes de qualquer outra tela (SPEC 3.2).
- OTA (EAS Update) só para correções de JavaScript, liberado só pelo dev (P22). Mudança nativa = novo build.
- Testes em aparelho com builds de desenvolvimento do EAS; fora das lojas na fase pessoal (P08).
