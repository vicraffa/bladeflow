# P27 — Permissões do painel: relatórios da atendente e gestão da equipe

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Ao estruturar o painel v1 ([`docs/painel-v1.md`](../painel-v1.md)), duas lacunas apareceram:
- A SPEC diz que o ADMIN vê os relatórios e que o BARBEIRO vê a própria produção (P02, P16), mas não diz o que a ATENDENTE vê.
- O login tem perfis N:N (ADMIN, ATENDENTE, BARBEIRO), mas nenhuma tela cria usuários da equipe, atribui perfis ou desativa alguém; a desativação revoga as sessões (P18).

## Perguntas
1. A atendente vê algum relatório?
2. A gestão da equipe entra no painel v1?

## Proposta
1. Só a visão de caixa, para conferir o dia com a maquininha e o Pix.
2. Sim, uma tela Equipe só para o ADMIN.

## Decisão
Proposta aceita.
1. **Atendente vê só o relatório de caixa**, de todas as unidades, com filtro e exportação CSV. Produção e assinaturas continuam só do ADMIN; o barbeiro continua vendo só a própria produção.
2. **Tela Equipe (somente ADMIN):**
   - criar usuário da equipe com nome e telefone, sem senha; o primeiro acesso é pelo fluxo de recuperação de senha (SPEC 3.2);
   - marcar perfis (N:N) e desativar o usuário, o que revoga as sessões (P18);
   - o usuário do barbeiro nasce no cadastro de barbeiro, já com o perfil BARBEIRO;
   - toda alteração gera registro em `auditoria`.

Refletido na SPEC 2, 3.1 e 6.1 (v1.14).

## Detalhes da implementação (08/12/2026)
Aprovados com as recomendações do plano da tela Equipe (SPEC 1.31, ADR-0030):
- A Equipe marca só ADMIN e ATENDENTE. O BARBEIRO aparece, mas nasce e sai no cadastro de barbeiro.
- Há reativação (`POST /v1/usuarios/{id}/reativacao`).
- Sempre resta ao menos um ADMIN ativo (409 `ULTIMO_ADMIN`), e o ADMIN não desativa a própria conta nem tira o próprio ADMIN (422 `PROPRIO_ACESSO`).
- Mudar os perfis encerra as sessões da pessoa: o token de acesso carrega os perfis.
- A conta não fica sem perfil da equipe (422 `SEM_PERFIL_DA_EQUIPE`); para tirar alguém, desativa-se a conta.
- Situação na lista: Ativo, Aguardando primeiro acesso (sem senha) ou Desativado.
- O telefone de uma conta de cliente ganha os perfis (P33); de alguém da equipe, 409 `JA_NA_EQUIPE`.
- Auditoria só com perfis e ativação, sem nome nem telefone.
