// Agendamento lido por várias telas (src/shared): tipo, chaves de cache da agenda e consulta de um agendamento. As outras operações da agenda ficam em features/agenda.
import type { Esquemas } from '@bladeflow/api-client'
import { useQuery } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Agendamento = Esquemas['AgendamentoResposta']

export interface FiltroDaDisponibilidade {
  unidadeId: number
  data: string
  servicoIds: number[]
  barbeiroId?: number
  clienteId?: number
}

export const agendaKeys = {
  tudo: ['agenda'] as const,
  dia: (unidadeId: number, data: string) => ['agenda', 'dia', unidadeId, data] as const,
  periodo: (unidadeId: number, inicio: string, fim: string) =>
    ['agenda', 'periodo', unidadeId, inicio, fim] as const,
  grade: (unidadeId: number, data: string) => ['agenda', 'grade', unidadeId, data] as const,
  agendamento: (id: number) => ['agenda', 'agendamento', id] as const,
  disponibilidade: (filtro: FiltroDaDisponibilidade) =>
    ['agenda', 'disponibilidade', filtro] as const,
  clientes: (busca: string) => ['agenda', 'clientes', busca] as const,
}

export function useAgendamento(id: number | null) {
  return useQuery({
    queryKey: agendaKeys.agendamento(id ?? 0),
    enabled: id != null,
    queryFn: () => exigir(api.GET('/v1/agendamentos/{id}', { params: { path: { id: id ?? 0 } } })),
  })
}
