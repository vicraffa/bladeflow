# P08 — Contas de desenvolvedor e quem paga

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não (bloqueia o cronograma)

## Contexto
| | Conta pessoal | Conta da barbearia (organização) |
|---|---|---|
| Nome na loja | O do desenvolvedor | O da barbearia |
| Google Play | Teste fechado: 12 testadores por 14 dias seguidos | Sem teste obrigatório |
| Exigência | Documento pessoal | CNPJ + D-U-N-S (gratuito, até ~30 dias) |
| Se o dev sair | Precisa transferir o app | Já é da barbearia |

## Perguntas
1. Em nome de quem ficam as contas Apple e Google?
2. E AWS, domínio e provedor de SMS?
3. Quem paga cada uma?

## Proposta
Tudo no nome da barbearia, com cartão dela, e o desenvolvedor como usuário convidado. Pedir o D-U-N-S agora.

## Decisão
Fase atual: projeto pessoal, ainda sem cliente.
- Não criar contas de loja (Apple, Google) agora. O app é testado em builds de desenvolvimento do Expo (EAS), fora das lojas.
- Infra numa conta AWS pessoal, toda descrita em código (IaC), para ser recriada na conta do cliente sem retrabalho.
- Quando houver cliente: Apple, Google, AWS, domínio e SMS no CNPJ e no cartão da barbearia, com o dev como usuário convidado; pedir o D-U-N-S logo no início (até ~30 dias).
- Motivo: publicar numa conta pessoal deixa o nome do dev na loja, exige o teste fechado de 14 dias do Google e obriga a transferir o app depois.

## Revisão (28/11/2026)
A infra saiu da AWS para uma VPS Hostinger ([ADR-0014](../adr/0014-infra-vps-hostinger.md)). Fase atual: VPS na conta Hostinger pessoal e bucket de backup na conta AWS pessoal, ambos descritos em código (OpenTofu). Quando houver cliente: conta Hostinger e conta AWS (só o bucket de backup) no CNPJ e no cartão da barbearia, com o dev como convidado. O resto da decisão não muda.
