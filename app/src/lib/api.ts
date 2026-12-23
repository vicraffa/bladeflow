// Instância do cliente de API do app, com o token de acesso e a renovação (transporte.ts).
import { criarCliente } from '@bladeflow/api-client'
import { URL_DA_API } from './config'
import { criarFetchComSessao } from './transporte'

export const api = criarCliente({ baseUrl: URL_DA_API, fetch: criarFetchComSessao() })

export { exigir } from '@bladeflow/api-client'
