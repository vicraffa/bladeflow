// Model dos Planos (SPEC 4.4, P37): lista com inativos, criar, editar, inativar e reativar. Toda
// mutação invalida também as assinaturas (o Contratar lista os planos ativos).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Esquemas } from '@bladeflow/api-client'
import { api, exigir } from '@/lib/api'

export type Plano = Esquemas['PlanoResposta']
export type DadosDoPlano = Esquemas['PlanoRequest']

export const planosKeys = {
  tudo: ['planos'] as const,
  lista: (incluirInativos: boolean) => ['planos', incluirInativos] as const,
}

export function usePlanosDaGestao(incluirInativos: boolean) {
  return useQuery({
    queryKey: planosKeys.lista(incluirInativos),
    queryFn: () => exigir(api.GET('/v1/planos', { params: { query: { incluirInativos } } })),
  })
}

function useMutacaoDoPlano<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSuccess: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: planosKeys.tudo }),
        cliente.invalidateQueries({ queryKey: ['assinaturas'] }),
      ]),
  })
}

export function useCriarPlano() {
  return useMutacaoDoPlano((dados: DadosDoPlano) => exigir(api.POST('/v1/planos', { body: dados })))
}

export function useEditarPlano() {
  return useMutacaoDoPlano(({ id, dados }: { id: number; dados: DadosDoPlano }) =>
    exigir(api.PUT('/v1/planos/{id}', { params: { path: { id } }, body: dados })),
  )
}

export function useAtivacaoDoPlano() {
  return useMutacaoDoPlano(({ id, ativo }: { id: number; ativo: boolean }) =>
    ativo
      ? exigir(api.POST('/v1/planos/{id}/reativacao', { params: { path: { id } } }))
      : exigir(api.POST('/v1/planos/{id}/inativacao', { params: { path: { id } } })),
  )
}
