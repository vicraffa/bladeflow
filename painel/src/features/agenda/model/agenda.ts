// Model da Agenda (ADR-0018): um hook do TanStack Query por operação. Toda mutação invalida as
// consultas da agenda; sem atualização otimista (a API é a fonte da verdade).
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Agendamento = Esquemas['AgendamentoResposta']
export type Grade = Esquemas['GradeResposta']
export type Disponibilidade = Esquemas['DisponibilidadeResposta']
export type ClienteVisto = Esquemas['ClienteVisto']
export type DadosDoAgendamento = Esquemas['AgendamentoRequest']
export type Cancelamento = Esquemas['CancelamentoResposta']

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

export function useAgendaDoDia(unidadeId: number | null, data: string) {
  return useQuery({
    queryKey: agendaKeys.dia(unidadeId ?? 0, data),
    enabled: unidadeId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/agenda', {
          params: { query: { inicio: data, fim: data, unidadeId: unidadeId ?? undefined } },
        }),
      ),
  })
}

/** Agendamentos de um período (Semana e Mês; a API aceita até 31 dias). */
export function useAgendaDoPeriodo(unidadeId: number | null, inicio: string, fim: string) {
  return useQuery({
    queryKey: agendaKeys.periodo(unidadeId ?? 0, inicio, fim),
    enabled: unidadeId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/agenda', {
          params: { query: { inicio, fim, unidadeId: unidadeId ?? undefined } },
        }),
      ),
  })
}

export function useGradeDoDia(unidadeId: number | null, data: string) {
  return useQuery({
    queryKey: agendaKeys.grade(unidadeId ?? 0, data),
    enabled: unidadeId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/agenda/grade', {
          params: { query: { unidadeId: unidadeId ?? 0, data } },
        }),
      ),
  })
}

export function useAgendamento(id: number | null) {
  return useQuery({
    queryKey: agendaKeys.agendamento(id ?? 0),
    enabled: id != null,
    queryFn: () => exigir(api.GET('/v1/agendamentos/{id}', { params: { path: { id: id ?? 0 } } })),
  })
}

export function useDisponibilidade(filtro: FiltroDaDisponibilidade | null) {
  return useQuery({
    queryKey: filtro ? agendaKeys.disponibilidade(filtro) : ['agenda', 'disponibilidade', null],
    enabled: filtro != null && filtro.servicoIds.length > 0,
    queryFn: () => {
      const f = filtro as FiltroDaDisponibilidade
      return exigir(
        api.GET('/v1/unidades/{id}/disponibilidade', {
          params: {
            path: { id: f.unidadeId },
            query: {
              data: f.data,
              servicoIds: f.servicoIds,
              barbeiroId: f.barbeiroId,
              clienteId: f.clienteId,
            },
          },
        }),
      )
    },
  })
}

/** Mínimo da busca, igual ao da API (ClientesDaRecepcao.BUSCA_MINIMA, P34). */
export const BUSCA_MINIMA = 3

/** Busca por nome ou telefone; só a partir de BUSCA_MINIMA caracteres. */
export function useBuscaDeClientes(busca: string) {
  const termo = busca.trim()
  return useQuery({
    queryKey: agendaKeys.clientes(termo),
    enabled: termo.length >= BUSCA_MINIMA,
    queryFn: () =>
      exigir(api.GET('/v1/clientes', { params: { query: { busca: termo, tamanho: 8 } } })),
  })
}

export function useCadastrarCliente() {
  return useMutation({
    mutationFn: (dados: { nome: string; telefone: string }) =>
      exigir(api.POST('/v1/clientes', { body: dados })),
  })
}

function useMutacaoDaAgenda<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    // Status e cancelamento mudam as pendências e o que o pagamento aceita.
    onSettled: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: agendaKeys.tudo }),
        cliente.invalidateQueries({ queryKey: ['pendencias'] }),
        cliente.invalidateQueries({ queryKey: ['pagamentos'] }),
      ]),
  })
}

/** A chave de idempotência é a mesma em todas as tentativas do mesmo formulário. */
export function useCriarAgendamento() {
  return useMutacaoDaAgenda(({ dados, chave }: { dados: DadosDoAgendamento; chave: string }) =>
    exigir(
      api.POST('/v1/agendamentos', {
        params: { header: { 'Idempotency-Key': chave } },
        body: dados,
      }),
    ),
  )
}

export type MudancaDeStatus = Esquemas['StatusRequest']

/** Concluir, não compareceu e a correção do NAO_ATUALIZADO (que aceita também CANCELADO). */
export function useMudarStatus() {
  return useMutacaoDaAgenda(({ id, mudanca }: { id: number; mudanca: MudancaDeStatus }) =>
    exigir(
      api.PATCH('/v1/agendamentos/{id}/status', {
        params: { path: { id } },
        body: mudanca,
      }),
    ),
  )
}

export function useCancelarAgendamento() {
  return useMutacaoDaAgenda(
    ({
      id,
      motivo,
      devolverMesmoAssim,
    }: {
      id: number
      motivo: 'CLIENTE' | 'BARBEARIA'
      devolverMesmoAssim: boolean
    }) =>
      exigir(
        api.POST('/v1/agendamentos/{id}/cancelamento', {
          params: { path: { id } },
          body: { motivo, devolverMesmoAssim },
        }),
      ),
  )
}
