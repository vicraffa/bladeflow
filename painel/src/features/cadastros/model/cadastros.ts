// Model dos Cadastros (ADR-0018, P33): um hook do TanStack Query por operação. Toda mutação
// invalida as consultas do cadastro; sem atualização otimista (a API é a fonte da verdade).
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export type Unidade = Esquemas['UnidadeResposta']
export type Intervalo = Esquemas['IntervaloResposta']
export type IntervaloEnviado = Esquemas['IntervaloJson']
export type Excecao = Esquemas['ExcecaoResposta']
export type Servico = Esquemas['ServicoResposta']
export type Barbeiro = Esquemas['BarbeiroResposta']
export type BarbeiroDetalhe = Esquemas['BarbeiroDetalheResposta']
export type Bloqueio = Esquemas['BloqueioResposta']
export type DadosDaUnidade = Esquemas['UnidadeRequest']
export type DadosDoServico = Esquemas['ServicoRequest']
export type DadosDoBarbeiro = Esquemas['BarbeiroRequest']
export type PrecoDoBarbeiro = Esquemas['PrecoRequest']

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

function useMutacaoDoCadastro<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSuccess: () => cliente.invalidateQueries({ queryKey: cadastrosKeys.tudo }),
  })
}

// Unidades

export function useUnidades(incluirInativas = false) {
  return useQuery({
    queryKey: cadastrosKeys.unidades(incluirInativas),
    queryFn: () =>
      exigir(api.GET('/v1/unidades', { params: { query: { incluirInativos: incluirInativas } } })),
  })
}

export function useCriarUnidade() {
  return useMutacaoDoCadastro((dados: DadosDaUnidade) =>
    exigir(api.POST('/v1/unidades', { body: dados })),
  )
}

export function useEditarUnidade() {
  return useMutacaoDoCadastro(({ id, dados }: { id: number; dados: DadosDaUnidade }) =>
    exigir(api.PUT('/v1/unidades/{id}', { params: { path: { id } }, body: dados })),
  )
}

export function useAtivacaoDaUnidade() {
  return useMutacaoDoCadastro(({ id, ativa }: { id: number; ativa: boolean }) =>
    ativa
      ? exigir(api.POST('/v1/unidades/{id}/reativacao', { params: { path: { id } } }))
      : exigir(api.POST('/v1/unidades/{id}/inativacao', { params: { path: { id } } })),
  )
}

export function useDefinirFuncionamento() {
  return useMutacaoDoCadastro(({ id, semana }: { id: number; semana: IntervaloEnviado[] }) =>
    exigir(api.PUT('/v1/unidades/{id}/funcionamento', { params: { path: { id } }, body: semana })),
  )
}

/**
 * Unidade com a semana de funcionamento. A edição usa o detalhe, e não o item da lista: a lista
 * da API devolve `funcionamento` vazio (bug relatado), e editar a partir dela apagaria a semana.
 */
export function useUnidade(id: number | null) {
  return useQuery({
    queryKey: cadastrosKeys.unidade(id ?? 0),
    enabled: id !== null,
    queryFn: () => exigir(api.GET('/v1/unidades/{id}', { params: { path: { id: id ?? 0 } } })),
  })
}

export function useExcecoes(unidadeId: number | null) {
  return useQuery({
    queryKey: cadastrosKeys.excecoes(unidadeId ?? 0),
    enabled: unidadeId !== null,
    queryFn: () =>
      exigir(api.GET('/v1/unidades/{id}/excecoes', { params: { path: { id: unidadeId ?? 0 } } })),
  })
}

export function useGravarExcecao() {
  return useMutacaoDoCadastro(
    ({
      unidadeId,
      data,
      abre,
      fecha,
      motivo,
    }: {
      unidadeId: number
      data: string
      abre?: string
      fecha?: string
      motivo: string
    }) =>
      exigir(
        api.PUT('/v1/unidades/{id}/excecoes/{data}', {
          params: { path: { id: unidadeId, data } },
          body: { abre, fecha, motivo },
        }),
      ),
  )
}

export function useApagarExcecao() {
  return useMutacaoDoCadastro(({ unidadeId, data }: { unidadeId: number; data: string }) =>
    exigir(
      api.DELETE('/v1/unidades/{id}/excecoes/{data}', {
        params: { path: { id: unidadeId, data } },
      }),
    ),
  )
}

// Serviços

export function useServicos(incluirInativos = false) {
  return useQuery({
    queryKey: cadastrosKeys.servicos(incluirInativos),
    queryFn: () => exigir(api.GET('/v1/servicos', { params: { query: { incluirInativos } } })),
  })
}

export function useCriarServico() {
  return useMutacaoDoCadastro((dados: DadosDoServico) =>
    exigir(api.POST('/v1/servicos', { body: dados })),
  )
}

export function useEditarServico() {
  return useMutacaoDoCadastro(({ id, dados }: { id: number; dados: DadosDoServico }) =>
    exigir(api.PUT('/v1/servicos/{id}', { params: { path: { id } }, body: dados })),
  )
}

export function useAtivacaoDoServico() {
  return useMutacaoDoCadastro(({ id, ativo }: { id: number; ativo: boolean }) =>
    ativo
      ? exigir(api.POST('/v1/servicos/{id}/reativacao', { params: { path: { id } } }))
      : exigir(api.POST('/v1/servicos/{id}/inativacao', { params: { path: { id } } })),
  )
}

// Barbeiros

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

export function useBarbeiro(id: number) {
  return useQuery({
    queryKey: cadastrosKeys.barbeiro(id),
    queryFn: () => exigir(api.GET('/v1/barbeiros/{id}', { params: { path: { id } } })),
  })
}

export function useCriarBarbeiro() {
  return useMutacaoDoCadastro((dados: DadosDoBarbeiro) =>
    exigir(api.POST('/v1/barbeiros', { body: dados })),
  )
}

export function useDefinirServicosDoBarbeiro() {
  return useMutacaoDoCadastro(({ id, precos }: { id: number; precos: PrecoDoBarbeiro[] }) =>
    exigir(api.PUT('/v1/barbeiros/{id}/servicos', { params: { path: { id } }, body: precos })),
  )
}

export function useDefinirJornada() {
  return useMutacaoDoCadastro(({ id, semana }: { id: number; semana: IntervaloEnviado[] }) =>
    exigir(api.PUT('/v1/barbeiros/{id}/jornada', { params: { path: { id } }, body: semana })),
  )
}

export function useRealocarBarbeiro() {
  return useMutacaoDoCadastro(({ id, unidadeId }: { id: number; unidadeId: number }) =>
    exigir(
      api.POST('/v1/barbeiros/{id}/realocacao', {
        params: { path: { id } },
        body: { unidadeId },
      }),
    ),
  )
}

export function useAtivacaoDoBarbeiro() {
  return useMutacaoDoCadastro(({ id, ativo }: { id: number; ativo: boolean }) =>
    ativo
      ? exigir(api.POST('/v1/barbeiros/{id}/reativacao', { params: { path: { id } } }))
      : exigir(api.POST('/v1/barbeiros/{id}/inativacao', { params: { path: { id } } })),
  )
}

export function useBloquear() {
  return useMutacaoDoCadastro(
    ({ id, inicio, fim, motivo }: { id: number; inicio: string; fim: string; motivo: string }) =>
      exigir(
        api.POST('/v1/barbeiros/{id}/bloqueios', {
          params: { path: { id } },
          body: { inicio, fim, motivo },
        }),
      ),
  )
}

export function useApagarBloqueio() {
  return useMutacaoDoCadastro((id: number) =>
    exigir(api.DELETE('/v1/bloqueios/{id}', { params: { path: { id } } })),
  )
}
