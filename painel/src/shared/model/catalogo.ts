// Catálogo da barbearia (src/shared): unidades, serviços e barbeiros, lidos por várias telas. A escrita fica em features/cadastros.
import type { Esquemas } from '@bladeflow/api-client'
import { useQuery } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Unidade = Esquemas['UnidadeResposta']
export type Servico = Esquemas['ServicoResposta']
export type Barbeiro = Esquemas['BarbeiroResposta']

export const cadastrosKeys = {
  tudo: ['cadastros'] as const,
  unidades: (incluirInativas: boolean) => ['cadastros', 'unidades', { incluirInativas }] as const,
  unidade: (id: number) => ['cadastros', 'unidades', id] as const,
  excecoes: (unidadeId: number) => ['cadastros', 'unidades', unidadeId, 'excecoes'] as const,
  servicos: (incluirInativos: boolean) => ['cadastros', 'servicos', { incluirInativos }] as const,
  barbeiros: (unidadeId: number | null, incluirInativos: boolean) =>
    ['cadastros', 'barbeiros', { unidadeId, incluirInativos }] as const,
  barbeiro: (id: number) => ['cadastros', 'barbeiros', id] as const,
}

export function useUnidades(incluirInativas = false) {
  return useQuery({
    queryKey: cadastrosKeys.unidades(incluirInativas),
    queryFn: () =>
      exigir(api.GET('/v1/unidades', { params: { query: { incluirInativos: incluirInativas } } })),
  })
}

export function useServicos(incluirInativos = false) {
  return useQuery({
    queryKey: cadastrosKeys.servicos(incluirInativos),
    queryFn: () => exigir(api.GET('/v1/servicos', { params: { query: { incluirInativos } } })),
  })
}

export function useBarbeiros(unidadeId: number | null, incluirInativos = false) {
  return useQuery({
    queryKey: cadastrosKeys.barbeiros(unidadeId, incluirInativos),
    queryFn: () =>
      exigir(
        api.GET('/v1/barbeiros', {
          params: { query: { unidadeId: unidadeId ?? undefined, incluirInativos } },
        }),
      ),
  })
}
