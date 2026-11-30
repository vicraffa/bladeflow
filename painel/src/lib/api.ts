// Instância do cliente de API do painel. Mesma origem: em desenvolvimento pelo proxy do Vite, em
// produção pelo Caddy (ADR-0019).
import { criarCliente } from '@bladeflow/api-client'
import { ErroDaApi } from './erros'
import { criarFetchComSessao } from './sessao'

export const api = criarCliente({
  baseUrl: typeof location === 'undefined' ? '' : location.origin,
  credentials: 'same-origin',
  fetch: criarFetchComSessao(),
})

interface Resultado<D> {
  data?: D
  error?: unknown
  response: Response
}

/** Devolve o corpo de sucesso ou lança `ErroDaApi` com o Problem Details. */
export async function exigir<D>(chamada: Promise<Resultado<D>>): Promise<D> {
  const { data, error, response } = await chamada
  if (!response.ok) throw new ErroDaApi(response.status, error)
  return data as D
}
