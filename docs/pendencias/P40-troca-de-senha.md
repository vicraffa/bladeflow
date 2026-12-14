# P40 — Troca de senha de quem está logado: sessões, tentativas e dados da conta

**Status:** Decidido (14/12/2026) · **Bloqueia o banco:** Não (sem migration: usa `usuario`, `token_renovacao`, `auditoria` e a tabela `bucket4j`)

## Contexto
A tela `/conta` do painel (painel-v1.md) prevê "Trocar senha, sair", e o app vai precisar do mesmo. A SPEC só tinha a recuperação de senha por código SMS (3.2), que serve a quem esqueceu a senha, não a quem está logado.

## Perguntas e decisões
1. **O que acontece com as sessões?** A troca encerra todas as **outras** sessões da pessoa (os tokens de renovação delas são revogados); a sessão atual continua, sem precisar entrar de novo. O token de acesso já emitido de outra sessão vale até expirar (no máximo 15 min), como no logout (P18).
2. **Senha atual errada:** 422 `SENHA_ATUAL_INCORRETA`. Depois de 5 falhas em 15 minutos, a troca fica bloqueada por até 15 minutos (429 `LIMITE_TENTATIVAS`). O contador é por usuário e separado do login: quem tem uma sessão roubada não bloqueia o login do dono.
3. **Senha nova igual à atual:** aceita, sem checagem extra (seria uma segunda verificação Argon2 sem ganho real).
4. **Dados da conta na tela:** nome, telefone e perfis, só leitura. `GET /v1/me` passa a trazer o telefone. A troca de telefone continua pela atendente (SPEC 7).
5. **Repetição e concorrência:** repetir o pedido depois de uma troca certa é recusado com `SENHA_ATUAL_INCORRETA`, sem efeito. A conta fica travada durante a troca, então duas trocas simultâneas se enfileiram e só uma passa.

## Detalhes fixados na implementação
- `PUT /v1/me/senha` com `{ senhaAtual, novaSenha }` → 204; senha nova de 8 a 128 caracteres (400 `VALIDACAO`); todos os perfis, app e painel.
- Conta desativada com token de acesso ainda válido → 401 `SESSAO_INVALIDA`.
- O limite de tentativas é conferido com a conta já travada (revisão do PR #34): pedidos simultâneos na fila veem as falhas de quem passou antes, e nenhum testa a senha depois de o limite acabar.
- Auditoria `SENHA_TROCADA` na mesma transação, com só o canal no snapshot (sem dado pessoal).
- Sem ADR: nenhuma decisão técnica nova (reaproveita a revogação por família do ADR-0013 e os limites do ADR-0016).

Refletido na SPEC 3.2, 6.1 e 7 (v1.32).
