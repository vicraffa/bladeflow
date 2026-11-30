// Transporte da sessão do painel (ADR-0013, ADR-0015, ADR-0019):
// - cookies httpOnly (o painel nunca lê token);
// - cabeçalho X-XSRF-TOKEN, lido do cookie XSRF-TOKEN, em POST, PUT, PATCH e DELETE;
// - um 401 dispara UMA renovação (voo único na aba e entre abas com navigator.locks) e a
//   requisição é repetida uma vez; se a renovação falhar, a sessão termina.

export const CAMINHO_RENOVACAO = '/v1/auth/renovacao'
const TRAVA = 'bladeflow-refresh'
const CHAVE_RENOVADO_EM = 'bladeflow.renovadoEm'
const METODOS_QUE_MUDAM = new Set(['POST', 'PUT', 'PATCH', 'DELETE'])

/** Rotas em que um 401 é a resposta final (credenciais), sem tentar renovar. */
const ROTAS_SEM_RENOVACAO = [
  '/v1/auth/login',
  '/v1/auth/renovacao',
  '/v1/auth/logout',
  '/v1/auth/recuperacao',
  '/v1/auth/cadastro',
]

type OuvinteDeFim = () => void
const ouvintes = new Set<OuvinteDeFim>()

/** Avisa quando a sessão termina (renovação recusada). Devolve a função que cancela. */
export function aoEncerrarSessao(ouvinte: OuvinteDeFim): () => void {
  ouvintes.add(ouvinte)
  return () => ouvintes.delete(ouvinte)
}

function encerrarSessao() {
  for (const ouvinte of ouvintes) ouvinte()
}

/** Valor do cookie não-httpOnly XSRF-TOKEN, ou null. */
export function lerTokenCsrf(): string | null {
  for (const parte of document.cookie.split(';')) {
    const [nome, ...valor] = parte.trim().split('=')
    if (nome === 'XSRF-TOKEN') return decodeURIComponent(valor.join('='))
  }
  return null
}

function comCsrf(requisicao: Request): Request {
  if (!METODOS_QUE_MUDAM.has(requisicao.method.toUpperCase())) return requisicao
  const token = lerTokenCsrf()
  if (!token) return requisicao
  const cabecalhos = new Headers(requisicao.headers)
  cabecalhos.set('X-XSRF-TOKEN', token)
  return new Request(requisicao, { headers: cabecalhos })
}

function lerRenovadoEm(): number {
  try {
    return Number(localStorage.getItem(CHAVE_RENOVADO_EM) ?? 0)
  } catch {
    return 0
  }
}

function gravarRenovadoEm(instante: number) {
  try {
    localStorage.setItem(CHAVE_RENOVADO_EM, String(instante))
  } catch {
    // sem armazenamento: as abas apenas renovam de novo (o servidor tolera 30 s)
  }
}

async function renovarNoServidor(fetchBase: typeof fetch): Promise<boolean> {
  const requisicao = comCsrf(
    new Request(new URL(CAMINHO_RENOVACAO, location.origin), {
      method: 'POST',
      credentials: 'same-origin',
    }),
  )
  try {
    const resposta = await fetchBase(requisicao)
    if (resposta.ok) gravarRenovadoEm(Date.now())
    return resposta.ok
  } catch {
    return false
  }
}

let emVoo: Promise<boolean> | null = null

/**
 * Renova a sessão uma única vez para todas as requisições que receberam 401 nesta aba. Entre
 * abas, a Web Locks API serializa: a aba que esperou a trava e encontra uma renovação mais nova
 * que o seu 401 não renova de novo.
 */
export function renovarSessao(fetchBase: typeof fetch = fetch): Promise<boolean> {
  if (emVoo) return emVoo
  const pedidaEm = Date.now()
  const renovar = async () => {
    if (lerRenovadoEm() > pedidaEm) return true
    return renovarNoServidor(fetchBase)
  }
  const travas = typeof navigator !== 'undefined' ? navigator.locks : undefined
  const promessa: Promise<boolean> = travas
    ? (async () => await travas.request(TRAVA, renovar))()
    : renovar()
  emVoo = promessa.finally(() => {
    emVoo = null
  })
  return emVoo
}

function precisaRenovar(requisicao: Request): boolean {
  const caminho = new URL(requisicao.url).pathname
  return !ROTAS_SEM_RENOVACAO.some((rota) => caminho.startsWith(rota))
}

/**
 * `fetch` do cliente de API: CSRF, renovação em voo único e uma repetição. O cabeçalho CSRF é
 * relido na repetição, porque a renovação troca o cookie XSRF-TOKEN.
 */
export function criarFetchComSessao(fetchBase: typeof fetch = (...a) => fetch(...a)) {
  return async function fetchComSessao(requisicao: Request): Promise<Response> {
    const copia = requisicao.clone()
    const resposta = await fetchBase(comCsrf(requisicao))
    if (resposta.status !== 401 || !precisaRenovar(requisicao)) return resposta
    const renovou = await renovarSessao(fetchBase)
    if (!renovou) {
      encerrarSessao()
      return resposta
    }
    const repetida = await fetchBase(comCsrf(copia))
    if (repetida.status === 401) encerrarSessao()
    return repetida
  }
}
