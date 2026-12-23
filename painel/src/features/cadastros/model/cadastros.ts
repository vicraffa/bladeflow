// Model dos Cadastros (ADR-0018, P33): um hook do TanStack Query por operação. Toda mutação
// invalida as consultas do cadastro; sem atualização otimista (a API é a fonte da verdade).
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'
import { agendaKeys } from '@/shared/model/agendamento'
import { cadastrosKeys } from '@/shared/model/catalogo'

export type Intervalo = Esquemas['IntervaloResposta']
export type IntervaloEnviado = Esquemas['IntervaloJson']
export type Excecao = Esquemas['ExcecaoResposta']
export type BarbeiroDetalhe = Esquemas['BarbeiroDetalheResposta']
export type Bloqueio = Esquemas['BloqueioResposta']
export type Afetado = Esquemas['AfetadoResposta']
export type DadosDaUnidade = Esquemas['UnidadeRequest']
export type DadosDoServico = Esquemas['ServicoRequest']
export type DadosDoBarbeiro = Esquemas['BarbeiroRequest']
export type PrecoDoBarbeiro = Esquemas['PrecoRequest']

function useMutacaoDoCadastro<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSuccess: () => cliente.invalidateQueries({ queryKey: cadastrosKeys.tudo }),
  })
}

// Mudança de barbeiro que pode afetar a agenda futura: também recarrega agenda e pendências.
function useMutacaoComAgendaFutura<V, R>(executar: (variaveis: V) => Promise<R>) {
  const cliente = useQueryClient()
  return useMutation({
    mutationFn: executar,
    onSuccess: () =>
      Promise.all([
        cliente.invalidateQueries({ queryKey: cadastrosKeys.tudo }),
        cliente.invalidateQueries({ queryKey: agendaKeys.tudo }),
        cliente.invalidateQueries({ queryKey: ['pendencias'] }),
      ]),
  })
}

// Unidades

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

// Prévias (P36): só leitura, sem invalidar nada. A View não chama estas funções; o ViewModel chama.

export function buscarPreviaDaJornada(id: number, semana: IntervaloEnviado[]): Promise<Afetado[]> {
  return exigir(
    api.POST('/v1/barbeiros/{id}/jornada/previa', { params: { path: { id } }, body: semana }),
  )
}

export function buscarPreviaDaRealocacao(id: number, unidadeId: number): Promise<Afetado[]> {
  return exigir(
    api.GET('/v1/barbeiros/{id}/realocacao/previa', {
      params: { path: { id }, query: { unidadeId } },
    }),
  )
}

export function buscarPreviaDaInativacao(id: number): Promise<Afetado[]> {
  return exigir(api.GET('/v1/barbeiros/{id}/inativacao/previa', { params: { path: { id } } }))
}

export function buscarPreviaDoBloqueio(
  id: number,
  inicio: string,
  fim: string,
): Promise<Afetado[]> {
  return exigir(
    api.GET('/v1/barbeiros/{id}/bloqueios/previa', {
      params: { path: { id }, query: { inicio, fim } },
    }),
  )
}

// Mudanças: `idsPrevia` vai na query, como confirmação dos afetados (P36).

export function useDefinirJornada() {
  return useMutacaoComAgendaFutura(
    ({ id, semana, idsPrevia }: { id: number; semana: IntervaloEnviado[]; idsPrevia?: number[] }) =>
      exigir(
        api.PUT('/v1/barbeiros/{id}/jornada', {
          params: { path: { id }, query: { idsPrevia } },
          body: semana,
        }),
      ),
  )
}

export function useRealocarBarbeiro() {
  return useMutacaoComAgendaFutura(
    ({ id, unidadeId, idsPrevia }: { id: number; unidadeId: number; idsPrevia?: number[] }) =>
      exigir(
        api.POST('/v1/barbeiros/{id}/realocacao', {
          params: { path: { id }, query: { idsPrevia } },
          body: { unidadeId },
        }),
      ),
  )
}

export function useAtivacaoDoBarbeiro() {
  return useMutacaoComAgendaFutura(
    ({ id, ativo, idsPrevia }: { id: number; ativo: boolean; idsPrevia?: number[] }) =>
      ativo
        ? exigir(api.POST('/v1/barbeiros/{id}/reativacao', { params: { path: { id } } }))
        : exigir(
            api.POST('/v1/barbeiros/{id}/inativacao', {
              params: { path: { id }, query: { idsPrevia } },
            }),
          ),
  )
}

export function useBloquear() {
  return useMutacaoComAgendaFutura(
    ({
      id,
      inicio,
      fim,
      motivo,
      idsPrevia,
    }: {
      id: number
      inicio: string
      fim: string
      motivo: string
      idsPrevia?: number[]
    }) =>
      exigir(
        api.POST('/v1/barbeiros/{id}/bloqueios', {
          params: { path: { id }, query: { idsPrevia } },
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
