# 0030 — Equipe: perfis por SQL condicional e trava dos ADMIN

**Status:** Aceito · **Data:** 2026-12-08

## Contexto
A tela Equipe (P27, SPEC 1.31) cria usuários, marca ADMIN e ATENDENTE, desativa e reativa. Duas regras pedem cuidado com concorrência: sempre resta um ADMIN ativo, e o token de acesso carrega os perfis por até 15 minutos. Um ADMIN que acabou de perder o perfil, ou de ser desativado, ainda passa no `@PreAuthorize` até o token vencer.

## Decisão
- **Rotas:** `GET|POST /v1/usuarios`, `PUT /v1/usuarios/{id}/perfis`, `POST /v1/usuarios/{id}/desativacao` e `/reativacao`, no módulo `identidade`, com `@PreAuthorize("hasRole('ADMIN')")` no caso de uso (`GestaoDaEquipe`).
- **Transições:** ativação por `UPDATE usuario SET ativo = ... WHERE id = ? AND ativo = <esperado>`; auditoria e encerramento das sessões só se a linha mudar. Repetir devolve o estado atual, sem efeito (ADR-0012). Perfis igual aos atuais também não fazem nada.
- **Último ADMIN:** desativar um ADMIN ou tirar o perfil ADMIN de alguém toma antes uma trava transacional (`pg_advisory_xact_lock`) e só então conta os ADMIN ativos, numa leitura nova. Dois ADMIN se desativando ao mesmo tempo ficam em fila e o segundo recebe 409 `ULTIMO_ADMIN`. A trava vem **antes** do `FOR UPDATE` na linha do alvo: a auditoria referencia quem fez (chave estrangeira em `usuario`), e com a ordem inversa dois ADMIN agindo um sobre o outro travavam em ordem cruzada (deadlock, pego pelo teste de concorrência).
- **Sessões:** mudar perfis ou desativar revoga todos os tokens de renovação da pessoa. O token de acesso em uso vale até vencer (no máximo 15 min); a renovação já recusa a conta desativada e o novo login traz os perfis novos.
- **Criação:** pela mesma porta do cadastro de barbeiro (`ContasDaEquipe.garantirPerfil`, P33), com a trava do telefone. Conta de cliente ganha os perfis; conta que já é da equipe responde 409 `JA_NA_EQUIPE`.
- **Auditoria:** entidade `usuario`, ações `EQUIPE_CRIADO`, `PERFIS_ALTERADOS`, `EQUIPE_DESATIVADO`, `EQUIPE_REATIVADO`; o retrato tem só perfis e ativação.

## Consequências
- Não há índice que garanta "ao menos um ADMIN": a garantia é a trava mais a contagem, coberta por teste de concorrência. Mudanças diretas no banco ficam fora dela.
- A trava dos ADMIN é tomada também quando o alvo não é ADMIN (desativação e perfis); é uma fila curta, numa tela de uso raro.
