// Sessão do app (ADR-0013): tokens no corpo das respostas, guardados no SecureStore e mantidos
// em memória para cada requisição. O estado (carregando, anônimo, autenticado) decide as rotas.
import type { Esquemas } from '@bladeflow/api-client'
import { apagarGuardado, guardar, lerGuardado } from './armazenamento'

export type EstadoDaSessao = 'carregando' | 'anonimo' | 'autenticado'

interface Tokens {
  tokenAcesso: string
  tokenRenovacao: string
}

let tokens: Tokens | null = null
let estado: EstadoDaSessao = 'carregando'
const ouvintes = new Set<() => void>()

function mudar(novo: EstadoDaSessao) {
  if (estado === novo) return
  estado = novo
  for (const ouvinte of ouvintes) ouvinte()
}

export function estadoDaSessao(): EstadoDaSessao {
  return estado
}

/** Avisa a cada mudança de estado. Devolve a função que cancela. */
export function ouvirSessao(ouvinte: () => void): () => void {
  ouvintes.add(ouvinte)
  return () => ouvintes.delete(ouvinte)
}

export function tokenDeAcesso(): string | null {
  return tokens?.tokenAcesso ?? null
}

export function tokenDeRenovacao(): string | null {
  return tokens?.tokenRenovacao ?? null
}

function lerTokens(texto: string | null): Tokens | null {
  if (!texto) return null
  try {
    const lido: unknown = JSON.parse(texto)
    if (
      typeof lido === 'object' &&
      lido !== null &&
      'tokenAcesso' in lido &&
      'tokenRenovacao' in lido &&
      typeof lido.tokenAcesso === 'string' &&
      typeof lido.tokenRenovacao === 'string'
    ) {
      return { tokenAcesso: lido.tokenAcesso, tokenRenovacao: lido.tokenRenovacao }
    }
  } catch {
    // conteúdo inválido: trata como sem sessão
  }
  return null
}

/** Lê a sessão guardada ao abrir o app. */
export async function carregarSessao(): Promise<void> {
  try {
    tokens = lerTokens(await lerGuardado())
  } catch {
    tokens = null
  }
  mudar(tokens ? 'autenticado' : 'anonimo')
}

/** Guarda os tokens de uma resposta de login, cadastro, recuperação ou renovação. */
export async function iniciarSessao(resposta: Esquemas['SessaoAppResponse']): Promise<void> {
  const { tokenAcesso, tokenRenovacao } = resposta
  if (!tokenAcesso || !tokenRenovacao) throw new Error('Resposta de sessão sem tokens')
  tokens = { tokenAcesso, tokenRenovacao }
  try {
    await guardar(JSON.stringify(tokens))
  } catch {
    // sem SecureStore disponível: a sessão vale até fechar o app
  }
  mudar('autenticado')
}

/** Esquece os tokens (logout, renovação recusada). */
export async function encerrarSessao(): Promise<void> {
  tokens = null
  try {
    await apagarGuardado()
  } catch {
    // nada guardado
  }
  mudar('anonimo')
}
