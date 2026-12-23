// `fetch` do cliente de API do app (ADR-0013, docs/padroes/frontend.md):
// - `Authorization: Bearer` com o token de acesso;
// - um 401 dispara UMA renovação (voo único) e a requisição é repetida uma vez;
// - renovação recusada (401) encerra a sessão; falha de rede não, para o app voltar a funcionar
//   quando a conexão voltar.
import { URL_DA_API } from './config'
import { encerrarSessao, iniciarSessao, tokenDeAcesso, tokenDeRenovacao } from './sessao'

export const CAMINHO_RENOVACAO = '/v1/auth/renovacao'

/** Rotas em que um 401 é a resposta final, sem tentar renovar. */
const ROTAS_SEM_RENOVACAO = [
  '/v1/auth/login',
  '/v1/auth/renovacao',
  '/v1/auth/logout',
  '/v1/auth/recuperacao',
  '/v1/auth/cadastro',
]

function comToken(requisicao: Request, token: string | null): Request {
  if (!token) return requisicao
  const cabecalhos = new Headers(requisicao.headers)
  cabecalhos.set('Authorization', `Bearer ${token}`)
  return new Request(requisicao, { headers: cabecalhos })
}

let emVoo: Promise<boolean> | null = null

async function renovarNoServidor(fetchBase: typeof fetch): Promise<boolean> {
  const tokenRenovacao = tokenDeRenovacao()
  if (!tokenRenovacao) return false
  let resposta: Response
  try {
    resposta = await fetchBase(
      new Request(`${URL_DA_API}${CAMINHO_RENOVACAO}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ tokenRenovacao }),
      }),
    )
  } catch {
    return false
  }
  if (resposta.ok) {
    try {
      await iniciarSessao(await resposta.json())
      return true
    } catch {
      return false
    }
  }
  if (resposta.status === 401) await encerrarSessao()
  return false
}

/** Renova a sessão uma única vez para todas as requisições que receberam 401 ao mesmo tempo. */
export function renovarSessao(fetchBase: typeof fetch = (...a) => fetch(...a)): Promise<boolean> {
  if (emVoo) return emVoo
  emVoo = renovarNoServidor(fetchBase).finally(() => {
    emVoo = null
  })
  return emVoo
}

function precisaRenovar(requisicao: Request): boolean {
  const caminho = new URL(requisicao.url).pathname
  return !ROTAS_SEM_RENOVACAO.some((rota) => caminho.startsWith(rota))
}

export function criarFetchComSessao(fetchBase: typeof fetch = (...a) => fetch(...a)) {
  return async function fetchComSessao(requisicao: Request): Promise<Response> {
    const copia = requisicao.clone()
    const tokenUsado = tokenDeAcesso()
    const resposta = await fetchBase(comToken(requisicao, tokenUsado))
    if (resposta.status !== 401 || !tokenUsado || !precisaRenovar(requisicao)) return resposta
    // Outra requisição pode ter renovado enquanto esta esperava: usa o token novo sem renovar.
    const atual = tokenDeAcesso()
    const renovou = atual !== null && atual !== tokenUsado ? true : await renovarSessao(fetchBase)
    if (!renovou) return resposta
    const repetida = await fetchBase(comToken(copia, tokenDeAcesso()))
    if (repetida.status === 401) await encerrarSessao()
    return repetida
  }
}
