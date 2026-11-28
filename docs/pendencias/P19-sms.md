# P19 — Proteção e parâmetros do SMS

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Rota pública de SMS é alvo de fraude por tráfego inflado (robô pede milhares de códigos para números caros).

## Proposta de proteção
1. Só números +55.
2. Limites: por número, 1 envio a cada 60 s e no máximo 5 por dia; por IP, 10 por hora; por dispositivo, similar (Bucket4j).
3. Play Integrity / App Attest numa segunda fase.
4. Teto diário (ex.: 300 SMS); ao atingir, suspende envios e alerta o admin.
5. Resposta neutra: "se o número estiver cadastrado, enviaremos o código".

## Parâmetros do código
| Item | Proposta |
|---|---|
| Tamanho | 6 dígitos |
| Validade | 5 minutos |
| Tentativas | 5 por código |
| Reenvio | Após 60 s, até 5 por dia |
| Armazenamento | Hash |

## Troca de número
Código no número novo, confirmação e liberação do antigo. Sem acesso ao antigo e sem senha: só a atendente troca, presencialmente.

## Perguntas
1. Aprova limites e parâmetros?
2. Qual teto diário de SMS?
3. Qual provedor?

## Decisão
Proposta aceita.
1. Limites e parâmetros como propostos (só +55; por número 1 a cada 60 s e 5 por dia; por IP 10 por hora; código de 6 dígitos, 5 minutos, 5 tentativas, guardado em hash; resposta neutra). Play Integrity / App Attest numa segunda fase.
2. Teto diário: 300 SMS; ao atingir, suspende os envios e alerta o admin.
3. Provedor: escolhido quando o envio de SMS for implementado, atrás da interface `CanalVerificacao` (P20). Em desenvolvimento, um canal falso escreve o código no log.
4. Troca de número: como proposto (código no número novo; sem acesso ao antigo e sem senha, só a atendente troca, presencialmente).
