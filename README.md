# BladeFlow

Sistema de gestão e agendamento para uma barbearia com múltiplas unidades.

- **Painel web** (React + Vite): agenda, barbeiros, serviços, planos, assinaturas, pagamentos e relatórios.
- **App do cliente** (Expo / React Native): cadastro por SMS, agendamento, saldo da assinatura e notificações.
- **API** (Java 21, Spring Boot 4, PostgreSQL, Flyway): monólito modular.

Os pagamentos são sempre presenciais; o sistema só os registra.

## Documentação

| Documento | Conteúdo |
|---|---|
| [`docs/SPEC.md`](docs/SPEC.md) | Regras de negócio do MVP (fonte da verdade) |
| [`docs/ARQUITETURA.md`](docs/ARQUITETURA.md) | Visão técnica, módulos, decisões transversais, infraestrutura |
| [`docs/padroes/`](docs/padroes/) | Padrões de código: [API](docs/padroes/api.md), [banco](docs/padroes/banco.md), [front-end](docs/padroes/frontend.md), [testes](docs/padroes/testes.md), [Git e CI](docs/padroes/git-e-ci.md), [infra](docs/padroes/infra.md) |
| [`docs/adr/`](docs/adr/README.md) | Decisões técnicas e o porquê de cada uma |
| [`docs/pendencias/`](docs/pendencias/README.md) | Histórico das decisões de negócio |

## Como rodar

- **API:** [`api/README.md`](api/README.md) (Java 21 e Docker).
- **Painel e pacotes:** Node 24 com `corepack enable`, depois `pnpm install` na raiz e `pnpm --filter painel dev`. Detalhes em [`painel/README.md`](painel/README.md).
- **App do cliente:** depois do `pnpm install`, `pnpm --filter app start` (Expo). Detalhes em [`app/README.md`](app/README.md).

## Estado

- **API:** sessão do painel e do app, cadastro pelo app com SMS, cadastro da barbearia (unidades, serviços, barbeiros e clientes), agenda completa (reserva, encaixe, cancelamento, status e redistribuição nas mudanças de barbeiro), assinaturas com ciclos e crédito na agenda, pagamento do atendimento, relatórios com CSV, equipe e troca de senha.
- **Painel v1:** quase todo pronto. Agenda por dia, semana e mês, pendências, clientes e ficha, assinaturas, planos, cadastros, relatórios, equipe, minha agenda e meu faturamento do barbeiro, e conta. As mudanças de barbeiro com agenda futura (realocação, inativação, jornada e bloqueios) mostram antes os agendamentos afetados e pedem confirmação (P12/P14/P36).
- **App do cliente:** base em Expo, a conta do cliente (entrar, criar conta com código SMS e aceite dos termos, recuperar a senha e sair) e o agendamento (unidade, serviços, barbeiro ou "qualquer um", horário e resumo com a cobertura da assinatura), com os próximos agendamentos no início, o detalhe com o cancelamento (com o aviso do prazo da unidade para o crédito voltar) e os agendamentos anteriores.
- **A fazer:** no app, saldo da assinatura, notificações, exclusão de conta e versão mínima; notificações e lembretes (módulo `notificacao`), pedidos de privacidade (módulo `privacidade`), infraestrutura e deploy (`infra/`).
