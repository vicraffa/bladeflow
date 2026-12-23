import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { instanteEmSaoPaulo } from '@bladeflow/dominio'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, problema, servidor } from '@/testes/servidor'
import { useDetalheDoBarbeiroVM } from './barbeiros'

const barbeiroAtivo = {
  barbeiro: { id: 1, nome: 'Ana Barbeira', unidadeId: 10, ativo: true, servicos: [] },
  jornada: [{ diaSemana: 1, inicio: '09:00', fim: '18:00' }],
  bloqueiosFuturos: [],
}

const barbeiroInativo = { ...barbeiroAtivo, barbeiro: { ...barbeiroAtivo.barbeiro, ativo: false } }

const afetado = (agendamentoId: number, clienteNome: string) => ({
  agendamentoId,
  inicio: '2026-12-23T13:00:00Z',
  fim: '2026-12-23T13:30:00Z',
  clienteId: 5,
  clienteNome,
  servicos: ['Corte'],
})

function prepararBarbeiro(barbeiro: typeof barbeiroAtivo = barbeiroAtivo) {
  servidor.use(
    http.get('/v1/barbeiros/1', () => json(barbeiro)),
    http.get('/v1/servicos', () => json([exemplos.corte])),
    http.get('/v1/unidades', () =>
      json([exemplos.unidadeCentro, { ...exemplos.unidadeNorte, id: 20, nome: 'Norte' }]),
    ),
  )
}

async function montar(barbeiro: typeof barbeiroAtivo = barbeiroAtivo) {
  prepararBarbeiro(barbeiro)
  const { result } = renderHook(() => useDetalheDoBarbeiroVM(1), {
    wrapper: criarEmbrulho('/cadastros/barbeiros/1'),
  })
  await waitFor(() => expect(result.current.nome).toBe(barbeiro.barbeiro.nome))
  await waitFor(() => expect(result.current.outrasUnidades).toHaveLength(1))
  return result
}

describe('Prévia da agenda futura nas mudanças de barbeiro', () => {
  it('sem afetados, realocar aplica direto sem idsPrevia e sem diálogo', async () => {
    const posts: string[][] = []
    servidor.use(
      http.get('/v1/barbeiros/1/realocacao/previa', () => json([])),
      http.post('/v1/barbeiros/1/realocacao', ({ request }) => {
        posts.push(new URL(request.url).searchParams.getAll('idsPrevia'))
        return json(null)
      }),
    )
    const result = await montar()

    act(() => result.current.setUnidadeNova('20'))
    await act(() => result.current.realocar())

    await waitFor(() => expect(posts).toHaveLength(1))
    expect(posts[0]).toEqual([])
    expect(result.current.confirmacao.aberto).toBe(false)
  })

  it('com afetados, abre o diálogo com a lista e confirma com os ids', async () => {
    const posts: string[][] = []
    servidor.use(
      http.get('/v1/barbeiros/1/realocacao/previa', () =>
        json([afetado(7, 'Maria Souza'), afetado(9, 'João Lima')]),
      ),
      http.post('/v1/barbeiros/1/realocacao', ({ request }) => {
        posts.push(new URL(request.url).searchParams.getAll('idsPrevia'))
        return json(null)
      }),
    )
    const result = await montar()

    act(() => result.current.setUnidadeNova('20'))
    await act(() => result.current.realocar())

    await waitFor(() => expect(result.current.confirmacao.aberto).toBe(true))
    expect(result.current.confirmacao.quantos).toBe('2 agendamentos futuros serão afetados.')
    expect(result.current.confirmacao.itens[0]?.cliente).toBe('Maria Souza')
    expect(posts).toEqual([])

    await act(() => result.current.confirmacao.confirmar())

    expect(posts).toEqual([['7', '9']])
  })

  it('lista mudou: busca a prévia de novo e mostra o aviso', async () => {
    let previas = 0
    const posts: string[][] = []
    servidor.use(
      http.get('/v1/barbeiros/1/realocacao/previa', () => {
        previas += 1
        return json(
          previas === 1
            ? [afetado(7, 'Maria Souza'), afetado(9, 'João Lima')]
            : [afetado(11, 'Carla Dias')],
        )
      }),
      http.post('/v1/barbeiros/1/realocacao', ({ request }) => {
        const ids = new URL(request.url).searchParams.getAll('idsPrevia')
        posts.push(ids)
        return ids.length === 2
          ? problema(422, 'CONFIRMACAO_NECESSARIA', { afetados: [7, 9] })
          : json(null)
      }),
    )
    const result = await montar()

    act(() => result.current.setUnidadeNova('20'))
    await act(() => result.current.realocar())
    await waitFor(() => expect(result.current.confirmacao.aberto).toBe(true))
    await act(() => result.current.confirmacao.confirmar())

    await waitFor(() => expect(result.current.confirmacao.mudou).toBe(true))
    expect(result.current.confirmacao.aberto).toBe(true)
    expect(result.current.confirmacao.quantos).toBe('1 agendamento futuro será afetado.')

    await act(() => result.current.confirmacao.confirmar())

    expect(posts).toEqual([['7', '9'], ['11']])
  })

  it('jornada: a prévia é um POST com a semana no corpo', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.post('/v1/barbeiros/1/jornada/previa', async ({ request }) => {
        corpos.push(await request.json())
        return json([])
      }),
      http.put('/v1/barbeiros/1/jornada', () => json(null)),
    )
    const result = await montar()

    await act(() => result.current.salvarJornada())

    await waitFor(() => expect(corpos).toHaveLength(1))
    expect(corpos[0]).toEqual([{ diaSemana: 1, inicio: '09:00', fim: '18:00' }])
  })

  it('bloqueio: a prévia leva inicio e fim na query', async () => {
    const consultas: URLSearchParams[] = []
    servidor.use(
      http.get('/v1/barbeiros/1/bloqueios/previa', ({ request }) => {
        consultas.push(new URL(request.url).searchParams)
        return json([])
      }),
      http.post('/v1/barbeiros/1/bloqueios', () => json(null)),
    )
    const result = await montar()

    act(() => {
      result.current.formBloqueio.setValue('inicioData', '2026-12-25')
      result.current.formBloqueio.setValue('inicioHora', '09:00')
      result.current.formBloqueio.setValue('fimData', '2026-12-25')
      result.current.formBloqueio.setValue('fimHora', '10:00')
      result.current.formBloqueio.setValue('motivo', 'Consulta')
    })
    await act(() => result.current.criarBloqueio())

    await waitFor(() => expect(consultas).toHaveLength(1))
    expect(consultas[0]?.get('inicio')).toBe(instanteEmSaoPaulo('2026-12-25', '09:00'))
    expect(consultas[0]?.get('fim')).toBe(instanteEmSaoPaulo('2026-12-25', '10:00'))
  })

  it('Voltar fecha sem aplicar', async () => {
    const inativacoes: string[] = []
    servidor.use(
      http.get('/v1/barbeiros/1/inativacao/previa', () => json([afetado(7, 'Maria Souza')])),
      http.post('/v1/barbeiros/1/inativacao', () => {
        inativacoes.push('inativacao')
        return json(null)
      }),
    )
    const result = await montar()

    await act(() => result.current.alternarSituacao())
    await waitFor(() => expect(result.current.confirmacao.aberto).toBe(true))
    act(() => result.current.confirmacao.fechar())

    expect(result.current.confirmacao.aberto).toBe(false)
    expect(inativacoes).toEqual([])
  })

  it('Voltar durante a confirmação não fecha nem aplica de novo', async () => {
    let liberar!: () => void
    const espera = new Promise<void>((r) => (liberar = r))
    const posts: string[][] = []
    servidor.use(
      http.get('/v1/barbeiros/1/realocacao/previa', () => json([afetado(7, 'Maria Souza')])),
      http.post('/v1/barbeiros/1/realocacao', async ({ request }) => {
        posts.push(new URL(request.url).searchParams.getAll('idsPrevia'))
        await espera
        return json(null)
      }),
    )
    const result = await montar()

    act(() => result.current.setUnidadeNova('20'))
    await act(() => result.current.realocar())
    await waitFor(() => expect(result.current.confirmacao.aberto).toBe(true))

    act(() => {
      void result.current.confirmacao.confirmar()
    })
    await waitFor(() => expect(result.current.confirmacao.ocupado).toBe(true))

    act(() => result.current.confirmacao.fechar())
    expect(result.current.confirmacao.aberto).toBe(true)

    await act(async () => {
      liberar()
    })
    await waitFor(() => expect(result.current.confirmacao.aberto).toBe(false))
    expect(posts).toEqual([['7']])
  })

  it('reativar não consulta a prévia', async () => {
    const previas: string[] = []
    const reativacoes: string[] = []
    servidor.use(
      http.get('/v1/barbeiros/1/inativacao/previa', () => {
        previas.push('previa')
        return json([])
      }),
      http.post('/v1/barbeiros/1/reativacao', () => {
        reativacoes.push('reativacao')
        return json(null)
      }),
    )
    const result = await montar(barbeiroInativo)

    await act(() => result.current.alternarSituacao())

    await waitFor(() => expect(reativacoes).toHaveLength(1))
    expect(previas).toEqual([])
  })
})
