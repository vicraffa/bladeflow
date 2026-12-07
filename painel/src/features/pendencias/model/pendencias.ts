// Model das Pendências (painel-v1.md): contagem para o menu e as abas, as três listas e a
// atribuição de barbeiro. Sem unidade, valem todas as unidades que o usuário vê.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export const TAMANHO_DA_PAGINA = 20

export const pendenciasKeys = {
  tudo: ['pendencias'] as const,
  contagem: (unidadeId: number | null) => ['pendencias', 'contagem', unidadeId] as const,
  semPagamento: (unidadeId: number | null, pagina: number) =>
    ['pendencias', 'sem-pagamento', unidadeId, pagina] as const,
  naoAtualizado: (unidadeId: number | null, pagina: number) =>
    ['pendencias', 'nao-atualizado', unidadeId, pagina] as const,
  semBarbeiro: (unidadeId: number | null) => ['pendencias', 'sem-barbeiro', unidadeId] as const,
  barbeirosLivres: (id: number) => ['pendencias', 'atribuicao', id] as const,
}

export function useContagemDePendencias(unidadeId: number | null, habilitada = true) {
  return useQuery({
    queryKey: pendenciasKeys.contagem(unidadeId),
    enabled: habilitada,
    queryFn: () =>
      exigir(
        api.GET('/v1/pendencias/contagem', {
          params: { query: { unidadeId: unidadeId ?? undefined } },
        }),
      ),
  })
}

export function useSemPagamento(unidadeId: number | null, pagina: number, habilitada: boolean) {
  return useQuery({
    queryKey: pendenciasKeys.semPagamento(unidadeId, pagina),
    enabled: habilitada,
    queryFn: () =>
      exigir(
        api.GET('/v1/pendencias/sem-pagamento', {
          params: {
            query: { unidadeId: unidadeId ?? undefined, pagina, tamanho: TAMANHO_DA_PAGINA },
          },
        }),
      ),
  })
}

export function useNaoAtualizado(unidadeId: number | null, pagina: number, habilitada: boolean) {
  return useQuery({
    queryKey: pendenciasKeys.naoAtualizado(unidadeId, pagina),
    enabled: habilitada,
    queryFn: () =>
      exigir(
        api.GET('/v1/pendencias/nao-atualizado', {
          params: {
            query: { unidadeId: unidadeId ?? undefined, pagina, tamanho: TAMANHO_DA_PAGINA },
          },
        }),
      ),
  })
}

export function useSemBarbeiro(unidadeId: number | null, habilitada: boolean) {
  return useQuery({
    queryKey: pendenciasKeys.semBarbeiro(unidadeId),
    enabled: habilitada,
    queryFn: () =>
      exigir(
        api.GET('/v1/pendencias/sem-barbeiro', {
          params: { query: { unidadeId: unidadeId ?? undefined } },
        }),
      ),
  })
}

/** Só os barbeiros livres que fazem todos os serviços, e quem ficou de fora com o motivo. */
export function useBarbeirosParaAtribuir(agendamentoId: number | null) {
  return useQuery({
    queryKey: pendenciasKeys.barbeirosLivres(agendamentoId ?? 0),
    enabled: agendamentoId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/agendamentos/{id}/atribuicao/barbeiros', {
          params: { path: { id: agendamentoId ?? 0 } },
        }),
      ),
  })
}

export function useAtribuirBarbeiro() {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: ({ id, barbeiroId }: { id: number; barbeiroId: number }) =>
      exigir(
        api.POST('/v1/agendamentos/{id}/atribuicao', {
          params: { path: { id } },
          body: { barbeiroId },
        }),
      ),
    onSettled: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: pendenciasKeys.tudo }),
        cliente.invalidateQueries({ queryKey: ['agenda'] }),
      ]),
  })
}
