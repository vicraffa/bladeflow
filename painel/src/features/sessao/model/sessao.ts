// Model da sessão: um hook do TanStack Query por operação.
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

export function useEntrar() {
  return useMutation({
    mutationFn: (dados: { telefone: string; senha: string }) =>
      exigir(api.POST('/v1/auth/login', { body: { ...dados, canal: 'PAINEL' } })),
  })
}

export function useSair() {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: () => exigir(api.POST('/v1/auth/logout')),
    onSettled: () => cliente.clear(),
  })
}

export function usePedirCodigo() {
  return useMutation({
    mutationFn: (telefone: string) =>
      exigir(api.POST('/v1/auth/recuperacao', { body: { telefone } })),
  })
}

export function useRedefinirSenha() {
  return useMutation({
    mutationFn: (dados: { telefone: string; codigo: string; novaSenha: string }) =>
      exigir(api.POST('/v1/auth/recuperacao/confirmacao', { body: { ...dados, canal: 'PAINEL' } })),
  })
}
