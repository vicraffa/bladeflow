import type { Esquemas } from '@bladeflow/api-client'
import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, problema, servidor } from '@/testes/servidor'
import { usePendenciasVM } from './usePendenciasVM'

const ag = (id: number, parcial: Partial<Esquemas['AgendamentoResposta']> = {}) => ({
  id,
  unidadeId: 10,
  unidadeNome: 'Centro',
  clienteNome: `Cliente ${id}`,
  barbeiroId: 1,
  barbeiroNome: 'Ana',
  inicio: '2026-12-01T13:00:00Z',
  fim: '2026-12-01T13:30:00Z',
  status: 'CONCLUIDO' as const,
  itens: [{ servicoId: 1, nome: 'Corte', preco: '40.00', duracaoMinutos: 30, coberto: false }],
  total: '40.00',
  valorDevido: '40.00',
  ...parcial,
})

function renderizar(url: string) {
  const consultas: string[] = []
  servidor.use(
    http.get('/v1/me', () => json(exemplos.admin)),
    http.get('/v1/pendencias/contagem', ({ request }) => {
      consultas.push(request.url)
      return json({ semPagamento: 21, naoAtualizado: 1, semBarbeiro: 1, total: 23 })
    }),
  )
  const r = renderHook(() => usePendenciasVM(), { wrapper: criarEmbrulho(url) })
  return { ...r, consultas }
}

describe('usePendenciasVM', () => {
  it('sem pagamento: contadores, "A receber", linhas, paginação e a unidade do topo', async () => {
    const pedidos: string[] = []
    servidor.use(
      http.get('/v1/pendencias/sem-pagamento', ({ request }) => {
        pedidos.push(request.url)
        return json({
          aReceber: '840.00',
          agendamentos: { itens: [ag(1)], pagina: 1, tamanho: 20, total: 21 },
        })
      }),
    )
    const { result, consultas } = renderizar('/pendencias?unidade=10&pagina=1')
    await waitFor(() => expect(result.current.semPagamento.linhas).toHaveLength(1))
    expect(result.current.abas.map((a) => a.contador)).toEqual([21, 1, 1])
    expect(result.current.semPagamento.aReceber.replace(/\s/g, ' ')).toBe('R$ 840,00')
    expect(result.current.semPagamento.linhas[0]).toMatchObject({
      cliente: 'Cliente 1',
      barbeiroUnidade: 'Ana · Centro',
      servicos: 'Corte',
    })
    expect(result.current.semPagamento.paginacao).toMatchObject({ texto: 'Página 2 de 2' })
    expect(result.current.semPagamento.paginacao.proxima).toBeUndefined()
    expect(new URL(pedidos[0]!).searchParams.get('unidadeId')).toBe('10')
    expect(new URL(pedidos[0]!).searchParams.get('pagina')).toBe('1')
    expect(new URL(consultas[0]!).searchParams.get('unidadeId')).toBe('10')

    act(() => result.current.semPagamento.registrar('1'))
    expect(result.current.registrando).toBe(1)
  })

  it('não atualizado: corrigir status manda a correção do agendamento da linha', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.get('/v1/pendencias/nao-atualizado', () =>
        json({ itens: [ag(7, { status: 'NAO_ATUALIZADO' })], pagina: 0, tamanho: 20, total: 1 }),
      ),
      http.patch('/v1/agendamentos/7/status', async ({ request }) => {
        corpos.push(await request.json())
        return json(ag(7))
      }),
    )
    const { result } = renderizar('/pendencias?aba=nao-atualizado')
    await waitFor(() => expect(result.current.naoAtualizado.linhas).toHaveLength(1))
    expect(result.current.naoAtualizado.linhas[0]!.celulas[3]).toBe('Não atualizado')
    act(() => result.current.naoAtualizado.corrigir('7'))
    expect(result.current.correcao.aberto).toBe(true)
    act(() => result.current.correcao.escolher('CONCLUIDO'))
    await act(() => result.current.correcao.salvar())
    expect(corpos).toEqual([{ status: 'CONCLUIDO' }])
    expect(result.current.correcao.aberto).toBe(false)
  })

  it('sem barbeiro: lista só os livres, atribui, e cancelar pela barbearia pede confirmação', async () => {
    const atribuicoes: unknown[] = []
    const cancelamentos: unknown[] = []
    servidor.use(
      http.get('/v1/pendencias/sem-barbeiro', () =>
        json([
          {
            agendamento: ag(9, { barbeiroId: undefined, barbeiroNome: undefined }),
            barbeiroAnteriorNome: 'Rui',
            motivo: 'Saiu da unidade',
          },
        ]),
      ),
      http.get('/v1/agendamentos/9/atribuicao/barbeiros', () =>
        json({
          livres: [{ id: 2, nome: 'Pedro', atendimentosNoDia: 3 }],
          foraDaLista: [{ id: 3, nome: 'Caio', porque: 'ocupado' }],
        }),
      ),
      http.post('/v1/agendamentos/9/atribuicao', async ({ request }) => {
        atribuicoes.push(await request.json())
        return json(ag(9))
      }),
      http.post('/v1/agendamentos/9/cancelamento', async ({ request }) => {
        cancelamentos.push(await request.json())
        return json({})
      }),
    )
    const { result } = renderizar('/pendencias?aba=sem-barbeiro')
    await waitFor(() => expect(result.current.semBarbeiro.linhas).toHaveLength(1))
    expect(result.current.semBarbeiro.linhas[0]!.celulas[2]).toBe('Era de Rui: Saiu da unidade')

    act(() => result.current.semBarbeiro.atribuir('9'))
    await waitFor(() => expect(result.current.atribuicao.barbeirosLivres).toHaveLength(1))
    expect(result.current.atribuicao.quemNaoAparece).toBe('Não aparecem: Caio (ocupado).')
    act(() => result.current.atribuicao.escolher('2'))
    await act(() => result.current.atribuicao.atribuir())
    expect(atribuicoes).toEqual([{ barbeiroId: 2 }])

    act(() => result.current.semBarbeiro.atribuir('9'))
    await act(() => result.current.atribuicao.cancelarPelaBarbearia())
    expect(cancelamentos).toEqual([])
    expect(result.current.atribuicao.confirmaCancelamento).toBe(true)
    await act(() => result.current.atribuicao.cancelarPelaBarbearia())
    expect(cancelamentos).toEqual([{ motivo: 'BARBEARIA', devolverMesmoAssim: false }])
  })
})

describe('usePendenciasVM: regressões da revisão (PR #21)', () => {
  it('achado 1: página vazia com total > 0 volta para a última página válida', async () => {
    const paginas: string[] = []
    servidor.use(
      http.get('/v1/pendencias/sem-pagamento', ({ request }) => {
        const p = new URL(request.url).searchParams.get('pagina') ?? '0'
        paginas.push(p)
        return json({
          aReceber: '40.00',
          agendamentos: {
            itens: p === '0' ? [ag(1)] : [],
            pagina: Number(p),
            tamanho: 20,
            total: 1,
          },
        })
      }),
    )
    const { result } = renderizar('/pendencias?pagina=1')
    await waitFor(() => expect(result.current.semPagamento.linhas).toHaveLength(1))
    expect(paginas).toEqual(['1', '0'])
  })

  it('achado 2: falha ao listar os barbeiros livres mostra erro, não "nenhum livre"', async () => {
    servidor.use(
      http.get('/v1/pendencias/sem-barbeiro', () =>
        json([{ agendamento: ag(9, { barbeiroId: undefined }), motivo: 'Saiu' }]),
      ),
      http.get('/v1/agendamentos/9/atribuicao/barbeiros', () => problema(500, 'ERRO_INTERNO')),
    )
    const { result } = renderizar('/pendencias?aba=sem-barbeiro')
    await waitFor(() => expect(result.current.semBarbeiro.linhas).toHaveLength(1))
    act(() => result.current.semBarbeiro.atribuir('9'))
    await waitFor(() => expect(result.current.atribuicao.erro).toBe(true))
  })
})
