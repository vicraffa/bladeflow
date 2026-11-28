# P28 — Motivo obrigatório na correção de pagamento e autor na auditoria

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim (coluna `auditoria.motivo`)

## Contexto
Na rodada 2 do painel, a correção de pagamento (forma, gorjeta, desconto) não pedia motivo; só a anulação pedia (`motivo_anulacao`, P15). Ao conferir a auditoria, apareceram duas lacunas:
- A tabela `auditoria` tinha `antes` e `depois`, mas nenhum campo para o motivo.
- Ela tinha `usuario_id`, mas a documentação não dizia de onde ele vem nem o que acontece quando quem altera é um job.

## Perguntas
1. A correção de pagamento exige motivo?
2. A auditoria precisa garantir quem fez cada alteração?

## Decisão
1. **Motivo obrigatório na correção de pagamento.** É um texto livre de 3 a 200 caracteres, com a orientação "não escreva dados pessoais" no campo. Fica em `auditoria.motivo`, no registro daquela correção: cada correção tem o seu, e a última correção não apaga as anteriores. Sem motivo, a API responde 400 `VALIDACAO`.
2. **Autor na auditoria:**
   - `auditoria.usuario_id` vem sempre do usuário autenticado (`UsuarioAutenticado`), nunca do corpo da requisição;
   - fica nulo só nas alterações feitas por job (expiração, `NAO_ATUALIZADO`), e nesse caso `acao` indica a origem (ex.: `EXPIRADA_PELO_SISTEMA`);
   - o painel mostra o nome de quem fez no histórico de cada agendamento e pagamento.
3. `auditoria.motivo` também guarda os motivos que já eram exigidos em outros fluxos (encaixe confirmado, devolução de crédito fora do prazo pelo ADMIN, desfazer cancelamento de assinatura). `pagamento.motivo_anulacao` continua no próprio pagamento (P15).

Refletido na SPEC 4.5 e 5 (v1.15), em `ARQUITETURA.md` (Auditoria) e em `padroes/testes.md`.
