// Model da Equipe (P27, ADR-0030): lista, criar, perfis, desativar e reativar. Só ADMIN.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Esquemas } from '@bladeflow/api-client'
import { api, exigir } from '@/lib/api'

export type UsuarioDaEquipe = Esquemas['UsuarioDaEquipe']
export type PerfilMarcavel = 'ADMIN' | 'ATENDENTE'

export const equipeKeys = { tudo: ['equipe'] as const }

export function useEquipe() {
  return useQuery({
    queryKey: equipeKeys.tudo,
    queryFn: () => exigir(api.GET('/v1/usuarios')),
  })
}

function useMutacaoDaEquipe<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSuccess: () => cliente.invalidateQueries({ queryKey: equipeKeys.tudo }),
  })
}

export function useCriarUsuario() {
  return useMutacaoDaEquipe((corpo: { nome: string; telefone: string; perfis: PerfilMarcavel[] }) =>
    exigir(api.POST('/v1/usuarios', { body: corpo })),
  )
}

export function useMudarPerfis() {
  return useMutacaoDaEquipe(({ id, perfis }: { id: number; perfis: PerfilMarcavel[] }) =>
    exigir(api.PUT('/v1/usuarios/{id}/perfis', { params: { path: { id } }, body: { perfis } })),
  )
}

export function useAtivacaoDoUsuario() {
  return useMutacaoDaEquipe(({ id, ativo }: { id: number; ativo: boolean }) =>
    ativo
      ? exigir(api.POST('/v1/usuarios/{id}/reativacao', { params: { path: { id } } }))
      : exigir(api.POST('/v1/usuarios/{id}/desativacao', { params: { path: { id } } })),
  )
}
