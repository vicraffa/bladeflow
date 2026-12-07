// Model de Clientes (painel-v1.md, rodada 3; ADR-0027): lista com busca e filtro, ficha, edição,
// histórico de atendimentos e a assinatura com os ciclos.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Esquemas } from '@bladeflow/api-client'
import { api, exigir } from '@/lib/api'
import { ErroDaApi } from '@/lib/erros'

export const TAMANHO_DA_PAGINA = 20
export const TAMANHO_DO_HISTORICO = 10
export const BUSCA_MINIMA = 3
export const OBSERVACOES_MAXIMO = 500

export type FiltroDeAssinatura = 'COM' | 'SEM' | 'EXPIRADA'
export type ClienteDaLista = Esquemas['ClienteDaRecepcao']
export type FichaDoCliente = Esquemas['FichaDoCliente']
export type ResumoDaAssinatura = Esquemas['AssinaturaDoCliente']
export type Assinatura = Esquemas['AssinaturaResposta']
export type Ciclo = Esquemas['CicloResposta']

export const clientesKeys = {
  tudo: ['clientes'] as const,
  lista: (busca: string, filtro: FiltroDeAssinatura | null, pagina: number) =>
    ['clientes', 'lista', busca, filtro, pagina] as const,
  ficha: (id: number) => ['clientes', 'ficha', id] as const,
  historico: (id: number, pagina: number) => ['clientes', 'historico', id, pagina] as const,
  assinatura: (id: number) => ['clientes', 'assinatura', id] as const,
  ciclos: (assinaturaId: number) => ['clientes', 'ciclos', assinaturaId] as const,
}

export function useClientes(busca: string, filtro: FiltroDeAssinatura | null, pagina: number) {
  return useQuery({
    queryKey: clientesKeys.lista(busca, filtro, pagina),
    placeholderData: (anterior) => anterior,
    queryFn: () =>
      exigir(
        api.GET('/v1/clientes', {
          params: {
            query: {
              busca: busca || undefined,
              assinatura: filtro ?? undefined,
              pagina,
              tamanho: TAMANHO_DA_PAGINA,
            },
          },
        }),
      ),
  })
}

export function useFicha(id: number) {
  return useQuery({
    queryKey: clientesKeys.ficha(id),
    queryFn: () => exigir(api.GET('/v1/clientes/{id}', { params: { path: { id } } })),
  })
}

export function useHistoricoDoCliente(id: number, pagina: number) {
  return useQuery({
    queryKey: clientesKeys.historico(id, pagina),
    placeholderData: (anterior) => anterior,
    queryFn: () =>
      exigir(
        api.GET('/v1/clientes/{id}/agendamentos', {
          params: { path: { id }, query: { pagina, tamanho: TAMANHO_DO_HISTORICO } },
        }),
      ),
  })
}

/** A ativa ou a mais recente; quem nunca assinou responde 404 e vira `null`. */
export function useAssinaturaDoCliente(id: number) {
  return useQuery({
    queryKey: clientesKeys.assinatura(id),
    queryFn: async () => {
      try {
        return await exigir(api.GET('/v1/clientes/{id}/assinatura', { params: { path: { id } } }))
      } catch (erro) {
        if (erro instanceof ErroDaApi && erro.status === 404) return null
        throw erro
      }
    },
  })
}

export function useCiclos(assinaturaId: number | null) {
  return useQuery({
    queryKey: clientesKeys.ciclos(assinaturaId ?? 0),
    enabled: assinaturaId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/assinaturas/{id}/ciclos', { params: { path: { id: assinaturaId ?? 0 } } }),
      ),
  })
}

export function useEditarCliente(id: number) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: (dados: { nome?: string; observacoes?: string }) =>
      exigir(api.PATCH('/v1/clientes/{id}', { params: { path: { id } }, body: dados })),
    onSettled: () => cliente.invalidateQueries({ queryKey: clientesKeys.tudo }),
  })
}
