# 0015 — Sessão: cookies do painel, CSRF, chave JWT por perfil e primeiro ADMIN por variáveis

**Status:** Aceito · **Data:** 2026-11-28 · **Detalha:** [ADR-0013](0013-autenticacao.md) (sem substituí-lo) · **Leitura do token substituída por** [ADR-0029](0029-csrf-do-painel.md)

## Contexto
O ADR-0013 definiu a sessão: JWT de acesso de 15 min, token de renovação com rotação por família e janela de tolerância de 30 s, cookies no painel e Bearer no app. Ao implementar (PR de identidade, parte 1), foi preciso decidir:
- como o painel recebe e protege os cookies;
- de onde vem a chave em cada ambiente;
- como nasce o primeiro ADMIN, já que o SMS chega só no PR seguinte;
- como validar o EdDSA com o Spring Security.

## Decisão
- **Rotas:** `POST /v1/auth/login` (campo `canal` com APP ou PAINEL), `POST /v1/auth/renovacao`, `POST /v1/auth/logout` e `GET /v1/me`. O APP recebe os tokens no corpo; o PAINEL recebe 204 e cookies.
- **Cookies do painel:** todos com `SameSite=Strict` e `Secure`, exceto no perfil `local`, que roda em http.

  | Cookie | Atributos |
  |---|---|
  | `bf_acesso` | HttpOnly, `Path=/v1`, 15 min |
  | `bf_renovacao` | HttpOnly, `Path=/v1/auth`, até o fim da sessão |
  | `XSRF-TOKEN` | **sem** HttpOnly, `Path=/` |

  Os três são gravados como cabeçalho `Set-Cookie` (`ResponseCookie`). O `CookieCsrfTokenRepository` do Spring Security grava o `XSRF-TOKEN` com `response.addCookie`, e esse cookie não chegou ao navegador no Tomcat, embora funcionasse nos testes com MockMvc.
- **CSRF:** a conferência é do Spring Security (cookie `XSRF-TOKEN` igual ao cabeçalho `X-XSRF-TOKEN`). Vale só para requisições que mudam estado, chegam com cookie de sessão e não têm `Authorization`. O app, com Bearer, e o login ficam de fora; o login é protegido pelo `SameSite=Strict`.
- **Leitura do token:** do cabeçalho Bearer ou do cookie `bf_acesso`. Nas rotas de login e renovação o token **não** é lido, para um cookie vencido não impedir de entrar de novo.
- **Validação do JWT:** o `NimbusJwtDecoder` padrão não seleciona chaves OKP (Ed25519) e recusa o token ("no matching key(s) found"). Por isso há um decodificador próprio e curto:
  - verifica a assinatura com o `Ed25519Verifier` do Nimbus;
  - aplica os validadores do Spring Security: validade, pelo `Clock` da aplicação (ADR-0004), e emissor `bladeflow`.
- **Chave por perfil:**
  - `local` e `test`: par Ed25519 gerado em memória ao subir (`bladeflow.jwt.temporaria=true`). Sem segredo no repositório; reiniciar derruba as sessões.
  - nuvem: `BLADEFLOW_JWT_CHAVE` (Ed25519 PKCS#8 em Base64) e `BLADEFLOW_JWT_KID`. **Sem elas, a API não sobe.** A pública é derivada da privada (BouncyCastle). Para gerar: `openssl genpkey -algorithm ed25519 -outform DER | base64 -w0`.
- **Dependências:**
  - `com.google.crypto.tink:tink`, que o Nimbus exige para Ed25519;
  - `org.bouncycastle:bcprov-jdk18on`, para o Argon2id e a derivação da chave pública.
- **Primeiro ADMIN:** ao subir, se não houver nenhum ADMIN e `BLADEFLOW_ADMIN_INICIAL_NOME`, `_TELEFONE` e `_SENHA` estiverem definidas:
  - cria o usuário com os perfis **ADMIN e ATENDENTE**, telefone verificado e senha em Argon2id;
  - grava a auditoria (`ADMIN_INICIAL_CRIADO`, `usuario_id` nulo);
  - loga só o id.

  Variáveis incompletas, senha com menos de 8 caracteres ou telefone já usado **impedem a subida**, com a mensagem do problema. Já existindo um ADMIN, as variáveis são ignoradas e podem sair do `.env`.
- **Duração da sessão:** fica como revisão da P18.
  - App: 30 dias **deslizantes**, contados de cada renovação.
  - Painel: 12 horas **fixas** desde o login; a renovação não estende.
- **Limpeza:** um job diário (04:30, São Paulo, com ShedLock) apaga tokens vencidos ou revogados há mais de 7 dias. Os tokens usados, mas ainda válidos, ficam, porque são eles que revelam a reutilização.

## Alternativas consideradas
- **`addCookie` do Spring para o CSRF:** não chegou ao navegador no Tomcat.
- **`NimbusJwtDecoder` com seletor de chaves:** não aceita OKP.
- **Chave JWT de desenvolvimento em arquivo:** é mais um segredo para gerenciar fora do repositório, sem ganho, porque a sessão em desenvolvimento pode cair ao reiniciar.
- **Primeiro ADMIN por comando manual:** é mais um passo de operação na VPS; as variáveis entram no mesmo `.env` dos demais segredos.

## Consequências
- O painel lê o `XSRF-TOKEN` e o envia como `X-XSRF-TOKEN` em todo POST, PUT, PATCH e DELETE. O cliente de API do painel faz isso automaticamente.
- O token de acesso continua válido até expirar (no máximo 15 min) depois do logout. É o custo do JWT sem lista de revogação, e ficou aceito.
- Testes obrigatórios, em `AutenticacaoIT`:
  - login com resposta neutra;
  - cookies e CSRF;
  - rotação, tolerância de 30 s e revogação da família;
  - renovação em paralelo;
  - expiração deslizante e fixa;
  - logout.
