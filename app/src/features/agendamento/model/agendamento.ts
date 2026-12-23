// Model do agendamento pelo app: catálogo da unidade, horários livres, criar, os meus agendamentos
// (próximos, histórico e um só) e cancelar.
import type { Esquemas } from '@bladeflow/api-client'
import {
  keepPreviousData,
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Unidade = Esquemas['UnidadeResposta']
export type Barbeiro = Esquemas['BarbeiroResposta']
export type Servico = Esquemas['ServicoResposta']
export type Disponibilidade = Esquemas['DisponibilidadeResposta']
export type Agendamento = Esquemas['AgendamentoResposta']
export type Cancelamento = Esquemas['CancelamentoResposta']

/** Itens por página do histórico. */
export const TAMANHO_DA_PAGINA = 20

export const agendamentoKeys = {
  unidades: ['agendamento', 'unidades'] as const,
  servicos: ['agendamento', 'servicos'] as const,
  barbeiros: (unidadeId: number) => ['agendamento', 'barbeiros', unidadeId] as const,
  disponibilidade: (filtro: FiltroDeHorarios) =>
    ['agendamento', 'disponibilidade', filtro] as const,
  /** Prefixo dos próximos e do histórico: invalidar este atualiza os dois. */
  meus: ['agendamento', 'meus'] as const,
  historico: ['agendamento', 'meus', 'historico'] as const,
  meu: (id: number) => ['agendamento', 'meu', id] as const,
}

export interface FiltroDeHorarios {
  unidadeId: number
  data: string
  servicoIds: number[]
  barbeiroId?: number
}

export function useUnidades() {
  return useQuery({
    queryKey: agendamentoKeys.unidades,
    queryFn: () => exigir(api.GET('/v1/unidades')),
    staleTime: 5 * 60_000,
  })
}

export function useServicos() {
  return useQuery({
    queryKey: agendamentoKeys.servicos,
    queryFn: () => exigir(api.GET('/v1/servicos')),
    staleTime: 5 * 60_000,
  })
}

export function useBarbeiros(unidadeId: number | null) {
  return useQuery({
    queryKey: agendamentoKeys.barbeiros(unidadeId ?? 0),
    queryFn: () =>
      exigir(api.GET('/v1/barbeiros', { params: { query: { unidadeId: unidadeId ?? 0 } } })),
    enabled: unidadeId !== null,
    staleTime: 5 * 60_000,
  })
}

export function useDisponibilidade(filtro: FiltroDeHorarios | null) {
  return useQuery({
    queryKey: agendamentoKeys.disponibilidade(filtro ?? { unidadeId: 0, data: '', servicoIds: [] }),
    queryFn: () => {
      const f = filtro as FiltroDeHorarios
      return exigir(
        api.GET('/v1/unidades/{id}/disponibilidade', {
          params: {
            path: { id: f.unidadeId },
            query: { data: f.data, servicoIds: f.servicoIds, barbeiroId: f.barbeiroId },
          },
        }),
      )
    },
    enabled: filtro !== null,
    placeholderData: keepPreviousData,
  })
}

export function useCriarAgendamento() {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: ({ pedido, chave }: { pedido: Esquemas['AgendamentoRequest']; chave: string }) =>
      exigir(
        api.POST('/v1/agendamentos', {
          body: pedido,
          params: { header: { 'Idempotency-Key': chave } },
        }),
      ),
    onSettled: () => cliente.invalidateQueries({ queryKey: agendamentoKeys.meus }),
  })
}

export function useMeusProximos() {
  return useQuery({
    queryKey: [...agendamentoKeys.meus, 'proximos'],
    queryFn: () =>
      exigir(api.GET('/v1/me/agendamentos', { params: { query: { periodo: 'PROXIMOS' } } })),
  })
}

export function useMeuHistorico() {
  return useInfiniteQuery({
    queryKey: agendamentoKeys.historico,
    queryFn: ({ pageParam }) =>
      exigir(
        api.GET('/v1/me/agendamentos', {
          params: {
            query: { periodo: 'HISTORICO', pagina: pageParam, tamanho: TAMANHO_DA_PAGINA },
          },
        }),
      ),
    initialPageParam: 0,
    getNextPageParam: (ultima, todas) => {
      const carregados = todas.reduce((soma, p) => soma + (p.itens?.length ?? 0), 0)
      return carregados < (ultima.total ?? 0) ? todas.length : undefined
    },
  })
}

export function useMeuAgendamento(id: number) {
  return useQuery({
    queryKey: agendamentoKeys.meu(id),
    queryFn: () => exigir(api.GET('/v1/me/agendamentos/{id}', { params: { path: { id } } })),
  })
}

/** Cancelar é idempotente na API: repetir devolve o estado atual, sem novo efeito. */
export function useCancelarMeu() {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: (id: number) =>
      exigir(api.POST('/v1/me/agendamentos/{id}/cancelamento', { params: { path: { id } } })),
    onSuccess: (resposta, id) => {
      if (resposta.agendamento) cliente.setQueryData(agendamentoKeys.meu(id), resposta.agendamento)
    },
    onSettled: (_resposta, _erro, id) => {
      void cliente.invalidateQueries({ queryKey: agendamentoKeys.meus })
      void cliente.invalidateQueries({ queryKey: agendamentoKeys.meu(id) })
    },
  })
}
