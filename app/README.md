# App do cliente

App da barbearia para o cliente: Expo + Expo Router + NativeWind. Padrões em [`docs/padroes/frontend.md`](../docs/padroes/frontend.md), decisões nos ADRs [0033](../docs/adr/0033-app-implementacao.md) e [0020](../docs/adr/0020-mvvm-nos-fronts.md).

## Pré-requisitos
- Node 24 (`.nvmrc`) com o corepack ligado (`corepack enable`).
- A API no perfil `local` (ver [`api/README.md`](../api/README.md)). Em desenvolvimento, o código SMS aparece no log da API (canal falso).
- Para abrir no aparelho: o app Expo Go ou um build de desenvolvimento do EAS (fora das lojas na fase pessoal, P08).

## Comandos (na raiz do repositório)
| O quê | Comando |
|---|---|
| Instalar tudo | `pnpm install` |
| Abrir o Metro (QR code para o aparelho) | `pnpm --filter app start` |
| Lint, tipos e testes do app | `pnpm --filter app lint`, `pnpm --filter app typecheck`, `pnpm --filter app test` |
| Build de conferência (web) | `pnpm --filter app build` |

- O endereço da API vem de `EXPO_PUBLIC_API_URL` (copie `app/.env.exemplo` para `app/.env`). No emulador Android, a máquina é `10.0.2.2`; num aparelho, use o IP da máquina na rede local.
- A versão web existe só para o build de conferência e as imagens das telas: lá a sessão fica só em memória. O app de verdade roda no iOS e no Android.

## Estrutura
```
app/                rotas (Expo Router): _layout (sessão), (auth)/, (cliente)/
src/
├── features/
│   ├── conta/       entrar, criar conta, recuperar a senha e sair
│   └── agendamento/ início, agendar, detalhe com o cancelamento e histórico
├── components/     Tela, Cabecalho, Campo, Botao, CaixaDeSelecao, Aviso, Opcao, Pilula, Avatar, Linha, Carregando
├── lib/            api, sessão (SecureStore e renovação), config, useAgora (hora que acompanha a tela aberta)
└── testes/         MSW e utilitários de teste
```

## Telas
- **Entrar:** telefone e senha (canal `APP`), com "Esqueci minha senha" e "Criar conta".
- **Criar conta:** nome, telefone, senha e o aceite da versão atual dos termos (`GET /v1/config/termos`); depois, o código SMS de 6 números, com "Enviar outro código".
- **Recuperar senha:** telefone, depois o código com a senha nova. Também é o primeiro acesso de quem foi cadastrado pela recepção.
- **Início:** saudação, "Agendar horário", os próximos agendamentos (`GET /v1/me/agendamentos`, com "Aguardando confirmação da barbearia" no `NAO_ATUALIZADO`), "Ver agendamentos anteriores" e "Sair". Tocar num agendamento abre o detalhe.
- **Agendar** (`/agendar`, SPEC 4.1, P04, P34, P38), em 4 passos:
  1. unidade (as ativas);
  2. serviços (os que algum barbeiro da unidade faz, com duração e "a partir de"), um ou mais;
  3. barbeiro, dia e horário numa tela só: um carrossel de barbeiros acima do dia, com "Qualquer um" já escolhido e cada barbeiro que faz todos os serviços com o preço dele; o dia (de hoje até hoje + 1 mês, atualizado se o dia virar com a tela aberta) e os horários livres (`GET /v1/unidades/{id}/disponibilidade`) mudam com o barbeiro escolhido. O avatar mostra as iniciais; a foto entra quando a API tiver fotos (P42);
  4. resumo com a cobertura da assinatura no dia e o valor a pagar na barbearia ("a partir de" em "Qualquer um"). No limite de agendamentos futuros do plano ou sem crédito de um serviço coberto, o resumo explica e não deixa confirmar, porque o avulso só é marcado pela recepção.
- Ao confirmar, o `POST /v1/agendamentos` vai com `Idempotency-Key` (UUID do `expo-crypto`): a mesma chave nas novas tentativas do mesmo pedido, outra se o pedido muda. Horário ocupado ou sobreposto volta para os horários. A tela de confirmado mostra o barbeiro e o valor que a API definiu.
- **Detalhe** (`/agendamento/{id}`, `GET /v1/me/agendamentos/{id}`): situação, quando, unidade, barbeiro, cada serviço com o preço ou "Coberto pela assinatura" e o valor a pagar (depois de concluído, o valor do atendimento; cancelado ou falta, sem valor). O de outra conta responde 404 e aparece como não encontrado.
- **Cancelar** (SPEC 4.3, P35): até o início do horário, com uma confirmação antes. Quando há crédito de assinatura, a confirmação diz até quando o crédito volta, pela antecedência da unidade (`antecedenciaCancelamentoHoras`), ou que o prazo já acabou. O aviso é só informativo: quem decide é a API (`POST /v1/me/agendamentos/{id}/cancelamento`), e a tela de cancelado mostra o `devolveCredito` da resposta. Depois do início, só a barbearia cancela (`JA_COMECOU`). Não há remarcação.
- **Agendamentos anteriores** (`/historico`): `periodo=HISTORICO`, de 20 em 20, com "Carregar mais"; tocar abre o detalhe.
