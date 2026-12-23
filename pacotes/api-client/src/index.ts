import createClient, { type ClientOptions } from 'openapi-fetch'
import type { components, paths } from './gerado/esquema'

export type { components, paths } from './gerado/esquema'

/** Schemas do contrato (`Esquemas['UnidadeResposta']`). Nunca escreva tipo de resposta à mão. */
export type Esquemas = components['schemas']

export type ClienteDaApi = ReturnType<typeof criarCliente>

/** Cliente tipado da API (`openapi-fetch`). O transporte (cookies, CSRF, renovação) é do chamador. */
export function criarCliente(opcoes: ClientOptions = {}) {
  return createClient<paths>(opcoes)
}

export * from './erros'
