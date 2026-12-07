// Model do pagamento do atendimento (SPEC 4.5, P39). Toda mutação invalida a agenda, as pendências
// e o histórico do pagamento; sem atualização otimista (a API calcula o valor).
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Pagamento = Esquemas['PagamentoResposta']
export type CorrecaoDoPagamento = Esquemas['CorrecaoRequest']
export type Forma = NonNullable<Esquemas['RegistroRequest']['forma']>

export const pagamentoKeys = {
  tudo: ['pagamentos'] as const,
  doAgendamento: (id: number) => ['pagamentos', id] as const,
}

/** Pagamentos do agendamento: o válido e os anulados, com as correções. */
export function usePagamentos(agendamentoId: number | null) {
  return useQuery({
    queryKey: pagamentoKeys.doAgendamento(agendamentoId ?? 0),
    enabled: agendamentoId != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/agendamentos/{id}/pagamentos', {
          params: { path: { id: agendamentoId ?? 0 } },
        }),
      ),
  })
}

function useMutacaoDoPagamento<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSettled: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: ['agenda'] }),
        cliente.invalidateQueries({ queryKey: ['pendencias'] }),
        cliente.invalidateQueries({ queryKey: pagamentoKeys.tudo }),
      ]),
  })
}

/** A chave de idempotência é a mesma em todas as tentativas do mesmo diálogo. */
export function useRegistrarPagamento() {
  return useMutacaoDoPagamento(
    ({ id, chave, forma, gorjeta }: { id: number; chave: string; forma: Forma; gorjeta: string }) =>
      exigir(
        api.POST('/v1/agendamentos/{id}/pagamentos', {
          params: { path: { id }, header: { 'Idempotency-Key': chave } },
          body: { forma, gorjeta },
        }),
      ),
  )
}

/** Desconto sem pagamento válido; com pagamento, o desconto muda pela correção. */
export function useAplicarDesconto() {
  return useMutacaoDoPagamento(
    ({ id, desconto, motivoDesconto }: { id: number; desconto: string; motivoDesconto?: string }) =>
      exigir(
        api.PUT('/v1/agendamentos/{id}/desconto', {
          params: { path: { id } },
          body: { desconto, motivoDesconto },
        }),
      ),
  )
}

export function useCorrigirPagamento() {
  return useMutacaoDoPagamento(({ id, correcao }: { id: number; correcao: CorrecaoDoPagamento }) =>
    exigir(api.PATCH('/v1/pagamentos/{id}', { params: { path: { id } }, body: correcao })),
  )
}

export function useAnularPagamento() {
  return useMutacaoDoPagamento(({ id, motivo }: { id: number; motivo: string }) =>
    exigir(
      api.POST('/v1/pagamentos/{id}/anulacao', { params: { path: { id } }, body: { motivo } }),
    ),
  )
}
