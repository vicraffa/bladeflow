// Model do agendamento pelo app: catálogo da unidade, horários livres, criar e os meus próximos.
import type { Esquemas } from '@bladeflow/api-client'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Unidade = Esquemas['UnidadeResposta']
export type Barbeiro = Esquemas['BarbeiroResposta']
export type Servico = Esquemas['ServicoResposta']
export type Disponibilidade = Esquemas['DisponibilidadeResposta']
export type Agendamento = Esquemas['AgendamentoResposta']

export const agendamentoKeys = {
  unidades: ['agendamento', 'unidades'] as const,
  servicos: ['agendamento', 'servicos'] as const,
  barbeiros: (unidadeId: number) => ['agendamento', 'barbeiros', unidadeId] as const,
  disponibilidade: (filtro: FiltroDeHorarios) =>
    ['agendamento', 'disponibilidade', filtro] as const,
  meus: ['agendamento', 'meus'] as const,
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
    queryKey: agendamentoKeys.meus,
    queryFn: () =>
      exigir(api.GET('/v1/me/agendamentos', { params: { query: { periodo: 'PROXIMOS' } } })),
  })
}
