# BladeFlow

Sistema de gestão e agendamento para uma barbearia com duas unidades.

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

## Estado

API com sessão, cadastro pelo app e cadastro da barbearia; a reserva na agenda está em PR. Painel com login, layout por perfil, Cadastros e os componentes da agenda; a ligação da agenda com a API vem a seguir.
