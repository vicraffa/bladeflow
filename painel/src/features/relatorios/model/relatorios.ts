// Model dos Relatórios (SPEC 3.1, P16, ADR-0028): uma consulta por visão, com o período e a
// unidade; o CSV é um link para a mesma rota com `.csv` (a sessão vai no cookie).
import type { Esquemas } from '@bladeflow/api-client'
import { useQuery } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Caixa = Esquemas['Caixa']
export type Producao = Esquemas['Producao']
export type RelatorioDeAssinaturas = Esquemas['Assinaturas']
export type Visao = 'caixa' | 'producao' | 'assinaturas'

export interface FiltroDoRelatorio {
  de: string
  ate: string
  unidadeId?: number
  barbeiroId?: number
}

export const relatoriosKeys = {
  tudo: ['relatorios'] as const,
  visao: (visao: Visao, filtro: FiltroDoRelatorio) => ['relatorios', visao, filtro] as const,
}

export function useCaixa(filtro: FiltroDoRelatorio | null) {
  return useQuery({
    queryKey: relatoriosKeys.visao('caixa', filtro ?? { de: '', ate: '' }),
    enabled: filtro != null,
    queryFn: () =>
      exigir(api.GET('/v1/relatorios/caixa', { params: { query: filtro ?? { de: '', ate: '' } } })),
  })
}

export function useProducao(filtro: FiltroDoRelatorio | null) {
  return useQuery({
    queryKey: relatoriosKeys.visao('producao', filtro ?? { de: '', ate: '' }),
    enabled: filtro != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/relatorios/producao', { params: { query: filtro ?? { de: '', ate: '' } } }),
      ),
  })
}

export function useRelatorioDeAssinaturas(filtro: FiltroDoRelatorio | null) {
  return useQuery({
    queryKey: relatoriosKeys.visao('assinaturas', filtro ?? { de: '', ate: '' }),
    enabled: filtro != null,
    queryFn: () =>
      exigir(
        api.GET('/v1/relatorios/assinaturas', {
          params: { query: filtro ?? { de: '', ate: '' } },
        }),
      ),
  })
}

/** Link do CSV com os mesmos filtros da tela. */
export function enderecoDoCsv(visao: Visao, filtro: FiltroDoRelatorio): string {
  const parametros = new URLSearchParams({ de: filtro.de, ate: filtro.ate })
  if (filtro.unidadeId) parametros.set('unidadeId', String(filtro.unidadeId))
  if (filtro.barbeiroId) parametros.set('barbeiroId', String(filtro.barbeiroId))
  return `/v1/relatorios/${visao}.csv?${parametros.toString()}`
}
