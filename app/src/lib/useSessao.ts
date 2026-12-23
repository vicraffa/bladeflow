import { useSyncExternalStore } from 'react'
import { estadoDaSessao, ouvirSessao, type EstadoDaSessao } from './sessao'

/** Estado da sessão para as rotas (carregando, anônimo ou autenticado). */
export function useEstadoDaSessao(): EstadoDaSessao {
  return useSyncExternalStore(ouvirSessao, estadoDaSessao, estadoDaSessao)
}
