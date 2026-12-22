// Sessão de quem está logado (src/shared): usada pelo layout e por várias telas.
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Me = Esquemas['MeResponse']

export const sessaoKeys = {
  me: ['sessao', 'me'] as const,
}

export const consultaDoMe = {
  queryKey: sessaoKeys.me,
  queryFn: () => exigir(api.GET('/v1/me')),
  staleTime: 5 * 60_000,
}

export function useMe() {
  return useQuery(consultaDoMe)
}

export function useSair() {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: () => exigir(api.POST('/v1/auth/logout')),
    onSettled: () => cliente.clear(),
  })
}
