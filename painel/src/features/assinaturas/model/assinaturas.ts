// Model das Assinaturas (SPEC 4.4, P29, P37; painel-v1.md, rodada 3): lista Ativas e Vencendo,
// planos para contratar, e as ações só do ADMIN. Contratar e renovar levam Idempotency-Key e o
// pagamento do ciclo no mesmo pedido. Toda mutação invalida assinaturas e clientes.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import type { Esquemas } from '@bladeflow/api-client'
import { api, exigir } from '@/lib/api'

export type Assinatura = Esquemas['AssinaturaResposta']
export type Plano = Esquemas['PlanoResposta']
export type FiltroDaLista = 'ATIVAS' | 'VENCENDO'
export type Forma = NonNullable<Esquemas['ContratacaoRequest']['forma']>

export const assinaturasKeys = {
  tudo: ['assinaturas'] as const,
  lista: (filtro: FiltroDaLista) => ['assinaturas', 'lista', filtro] as const,
  planos: ['assinaturas', 'planos'] as const,
}

export function useAssinaturas(filtro: FiltroDaLista) {
  return useQuery({
    queryKey: assinaturasKeys.lista(filtro),
    queryFn: () => exigir(api.GET('/v1/assinaturas', { params: { query: { filtro } } })),
  })
}

/** Só os planos ativos se contratam; o inativo ainda renova (P37). */
export function usePlanos(habilitada: boolean, incluirInativos = false) {
  return useQuery({
    queryKey: [...assinaturasKeys.planos, incluirInativos],
    enabled: habilitada,
    queryFn: () => exigir(api.GET('/v1/planos', { params: { query: { incluirInativos } } })),
  })
}

function useMutacaoDaAssinatura<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSettled: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: assinaturasKeys.tudo }),
        cliente.invalidateQueries({ queryKey: ['clientes'] }),
      ]),
  })
}

export function useContratar() {
  return useMutacaoDaAssinatura(
    ({
      chave,
      ...body
    }: {
      chave: string
      clienteId: number
      planoId: number
      unidadeId: number
      forma: Forma
    }) =>
      exigir(
        api.POST('/v1/assinaturas', { params: { header: { 'Idempotency-Key': chave } }, body }),
      ),
  )
}

export function useRenovar() {
  return useMutacaoDaAssinatura(
    ({
      id,
      chave,
      ...body
    }: {
      id: number
      chave: string
      numeroCiclo: number
      unidadeId: number
      forma: Forma
    }) =>
      exigir(
        api.POST('/v1/assinaturas/{id}/renovacao', {
          params: { path: { id }, header: { 'Idempotency-Key': chave } },
          body,
        }),
      ),
  )
}

export function useCancelar() {
  return useMutacaoDaAssinatura((id: number) =>
    exigir(api.POST('/v1/assinaturas/{id}/cancelamento', { params: { path: { id } } })),
  )
}

export function useDesfazerCancelamento() {
  return useMutacaoDaAssinatura((id: number) =>
    exigir(api.DELETE('/v1/assinaturas/{id}/cancelamento', { params: { path: { id } } })),
  )
}

export function useCorrigirPagamentoDoCiclo() {
  return useMutacaoDaAssinatura(
    ({ id, correcao }: { id: number; correcao: Esquemas['CorrecaoRequest'] }) =>
      exigir(api.PATCH('/v1/pagamentos/{id}', { params: { path: { id } }, body: correcao })),
  )
}
