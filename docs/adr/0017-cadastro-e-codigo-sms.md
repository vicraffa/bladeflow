# 0017 — Cadastro, código SMS e recuperação: canal, HMAC, uso único e limites de envio

**Status:** Aceito · **Data:** 2026-11-29

## Contexto
O app precisa de cadastro com código SMS e de recuperação de senha. A recuperação também é o primeiro acesso de quem foi cadastrado pela recepção (SPEC 3.2). A P19 fixou o código (6 dígitos, 5 min, 5 tentativas, guardado em hash) e os limites de envio. A P32 decidiu provedor, resposta para número com conta, teto e termos. Faltava decidir como implementar com as regras de idempotência (ADR-0012) e sem revelar quais números têm conta.

## Decisão
- **Rotas públicas** em `/v1/auth`:

  | Rota | Resposta |
  |---|---|
  | `POST /cadastro` | 202, sempre igual |
  | `POST /cadastro/confirmacao` | 200, sessão do APP |
  | `POST /recuperacao` | 202, sempre igual |
  | `POST /recuperacao/confirmacao` | sessão no formato do login: APP no corpo, PAINEL em cookies |

  Mais `GET /v1/config/termos`. Todas ficam fora do CSRF, como o login: protegidas pelo `SameSite=Strict`.
- **Canal:** a interface `CanalVerificacao` (`disponivel()`, `enviar()`), escolhida por `bladeflow.sms.canal`. O canal `falso` (local/test) escreve no log com o telefone mascarado; o `desligado`, padrão, recusa com 503.
- **Código:**
  - 6 dígitos de `SecureRandom`; no banco, só o **HMAC-SHA256** com `BLADEFLOW_SMS_SEGREDO` (32 ou mais caracteres; obrigatório fora de local/test, onde é gerado em memória);
  - um código novo invalida os anteriores da mesma finalidade;
  - a conferência é por `UPDATE` condicional:
    1. gasta a tentativa (`tentativas < 5 AND NOT usado AND expira_em > agora`);
    2. compara em tempo constante;
    3. marca o uso (`AND NOT usado`), que só uma requisição consegue.
  - A transação não desfaz a tentativa ao recusar (`noRollbackFor`).
  - Toda falha responde 422 `CODIGO_INVALIDO`, com a mesma mensagem.
- **Cadastro:**
  1. termos;
  2. limites de envio;
  3. hash Argon2 da senha, fora de transação e no teto de 4 execuções simultâneas do ADR-0016;
  4. transação com `pg_advisory_xact_lock` pelo telefone.
  - Na transação: sem conta, cria (ou refaz) o usuário **não verificado** e envia o código; com conta, envia o SMS de orientação.
  - A confirmação verifica o telefone, dá o perfil CLIENTE, cria a linha em `cliente` e abre a sessão.
- **Recuperação:**
  - envia código só para conta ativa e não anonimizada, mas os limites são gastos em todo pedido;
  - a confirmação grava a senha nova, verifica o telefone, **encerra todas as sessões** do usuário, audita `SENHA_REDEFINIDA` e abre a sessão no canal pedido.
- **Limites de envio** (Bucket4j, ADR-0016), checados antes de qualquer gravação:

  | Limite | Valor | Resposta |
  |---|---|---|
  | Por IP | 10 por hora | 429 `LIMITE_ENVIO` + `Retry-After` |
  | Por número | 1 a cada 60 s e 5 em 24 h | 429 `LIMITE_ENVIO` + `Retry-After` |
  | Teto do dia de São Paulo | `bladeflow.sms.teto` (300); a chave inclui a data | 503 `ENVIO_INDISPONIVEL` |

  - O teto é consultado antes e gasto só quando um SMS sai de fato, para a resposta não mudar entre número com e sem conta.
  - O primeiro pedido recusado pelo teto no dia insere um alerta para cada ADMIN, com `ON CONFLICT (chave) DO NOTHING`, numa transação própria para o alerta ficar mesmo com o pedido recusado. Também sai um log ERROR.
- **Limites das confirmações** (cadastro e recuperação), checados antes de qualquer consulta e iguais para número com e sem conta:
  - por IP: 20 por minuto;
  - por telefone: 5 falhas em 15 min bloqueiam o número; acerto não conta;
  - resposta 429 `LIMITE_TENTATIVAS` com `Retry-After`, como no login.

  Sem conta ou sem código, o HMAC é comparado do mesmo jeito. A diferença que sobra é de 1 a 2 consultas ao banco; o limite torna inviável juntar amostras suficientes para medir isso (apontamento da revisão automática do PR).
- **Cadastro não confirmado expira em 1 hora** (SPEC 5): um job a cada 15 min (ShedLock) apaga o usuário com códigos e aceites. A conta da recepção (sem senha) e as confirmadas ficam.
- **Notificação sem o módulo `notificacao`:** por enquanto o alerta é um `INSERT` direto na tabela. Vira evento (ADR-0007) quando o módulo existir.

## Alternativas consideradas
- **Hash comum (SHA-256) do código:** com 1 milhão de combinações, quem lê o banco descobre o código na hora. O HMAC exige o segredo do servidor.
- **Avisar "número já cadastrado" (409):** mais simples para o app, mas revela quais números têm conta.
- **Integrar um provedor já:** exige conta e crédito sem haver cliente; a interface deixa a troca sem impacto.
- **Gastar o teto também quando não há SMS:** deixaria um ataque com números aleatórios suspender o envio para todos.

## Consequências
- Na nuvem, sem provedor, cadastro e recuperação pelo app respondem 503. Até haver provedor, o cliente entra pela conta criada pela recepção mais a recuperação, que também depende de SMS. Ou seja: **o app só funciona de ponta a ponta com um provedor**. Isso fica aceito na fase pessoal.
- `BLADEFLOW_SMS_SEGREDO` passa a ser obrigatória na nuvem.
- **Obrigatório no PR do provedor de SMS:** enviar depois do commit, de forma assíncrona (evento, ADR-0007). Com um provedor real, o envio leva centenas de milissegundos e só acontece quando há conta (recuperação), o que revelaria a conta pelo tempo de resposta numa requisição só.
- Testes obrigatórios: `CadastroIT`, `RecuperacaoIT`, `LimitesDeEnvioIT`, `LimitesDeConfirmacaoIT`, `TetoDeSmsIT`, `ExpirarCadastrosPendentesIT` e `CodigosDeVerificacaoTest`.
