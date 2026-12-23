// Instância do cliente de API do painel. Mesma origem: em desenvolvimento pelo proxy do Vite, em
// produção pelo Caddy (ADR-0019).
import { criarCliente } from '@bladeflow/api-client'
import { criarFetchComSessao } from './sessao'

export const api = criarCliente({
  baseUrl: typeof location === 'undefined' ? '' : location.origin,
  credentials: 'same-origin',
  fetch: criarFetchComSessao(),
})

export { exigir } from '@bladeflow/api-client'
