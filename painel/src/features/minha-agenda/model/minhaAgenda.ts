// Model da Minha agenda do barbeiro: a moldura do próprio dia (`/v1/me/grade`) e os agendamentos
// do dia (`/v1/agenda`, que para o barbeiro já vem só com os dele e sem telefone).
import { useQuery } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export const minhaAgendaKeys = {
  tudo: ['minha-agenda'] as const,
  grade: (data: string) => ['minha-agenda', 'grade', data] as const,
  dia: (data: string) => ['minha-agenda', 'dia', data] as const,
}

export function useMinhaGrade(data: string) {
  return useQuery({
    queryKey: minhaAgendaKeys.grade(data),
    queryFn: () => exigir(api.GET('/v1/me/grade', { params: { query: { data } } })),
  })
}

export function useMeuDia(data: string) {
  return useQuery({
    queryKey: minhaAgendaKeys.dia(data),
    queryFn: () =>
      exigir(api.GET('/v1/agenda', { params: { query: { inicio: data, fim: data } } })),
  })
}
