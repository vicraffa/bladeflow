import type { Esquemas } from '@bladeflow/api-client'
import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { json, problema, servidor } from '@/testes/servidor'
import { useNovoAgendamentoVM } from './useNovoAgendamentoVM'

const DIA = '2026-12-07'
const cliente: Esquemas['ClienteVisto'] = { id: 7, nome: 'Diego Rocha', telefone: '+5511912345678' }
const disponibilidade: Esquemas['DisponibilidadeResposta'] = {
  data: DIA,
  duracaoMinutos: 30,
  horarios: [
    { inicio: `${DIA}T10:00:00-03:00`, barbeiroIds: [1], aPartirDe: '40.00' },
    { inicio: `${DIA}T10:30:00-03:00`, barbeiroIds: [1], aPartirDe: '40.00' },
  ],
  barbeiros: [{ id: 1, nome: 'Ana', preco: '40.00', atendimentosNoDia: 2 }],
  deFora: [{ id: 2, nome: 'Bruno', servicosQueNaoFaz: ['Barba'] }],
  cobertura: { servicos: [{ servicoId: 1, coberto: false }], limiteAtingido: false },
}

function preparar() {
  const pedidos: { chave: string | null; corpo: Esquemas['AgendamentoRequest'] }[] = []
  const respostas: Response[] = []
  servidor.use(
    http.get('/v1/servicos', () =>
      json([{ id: 1, nome: 'Corte', duracaoMinutos: 30, precoReferencia: '40.00', ativo: true }]),
    ),
    http.get('/v1/barbeiros', () =>
      json([
        {
          id: 1,
          nome: 'Ana',
          unidadeId: 10,
          ativo: true,
          servicos: [{ servicoId: 1, nome: 'Corte', duracaoMinutos: 30, preco: '40.00' }],
        },
      ]),
    ),
    http.get('/v1/clientes', () => json({ itens: [cliente], pagina: 0, tamanho: 8, total: 1 })),
    http.get('/v1/unidades/10/disponibilidade', () => json(disponibilidade)),
    http.post('/v1/agendamentos', async ({ request }) => {
      pedidos.push({
        chave: request.headers.get('Idempotency-Key'),
        corpo: (await request.json()) as Esquemas['AgendamentoRequest'],
      })
      return respostas.shift() ?? json({ id: 99 }, 201)
    }),
  )
  return { pedidos, respostas }
}

function renderizar(aoCriar = () => undefined) {
  return renderHook(
    () =>
      useNovoAgendamentoVM({
        unidadeId: 10,
        unidadeNome: 'Centro',
        dataInicial: DIA,
        encaixe: false,
        aoCriar,
      }),
    { wrapper: criarEmbrulho() },
  )
}

async function preencher(result: { current: ReturnType<typeof useNovoAgendamentoVM> }) {
  act(() => result.current.setBusca('Die'))
  await waitFor(() => expect(result.current.resultados).toHaveLength(1))
  act(() => result.current.resultados[0]!.escolher())
  await waitFor(() => expect(result.current.servicos).toHaveLength(1))
  act(() => result.current.marcarServico('1'))
  await waitFor(() => expect(result.current.horarios).toHaveLength(2))
}

describe('useNovoAgendamentoVM', () => {
  it('monta barbeiros com "Qualquer um", quem ficou de fora e o resumo com o preço', async () => {
    preparar()
    const { result } = renderizar()
    await preencher(result)
    expect(result.current.barbeiros.map((b) => b.nome)).toEqual(['Qualquer um', 'Ana'])
    expect(result.current.barbeiros[0]!.valor).toMatch(/^a partir de R\$\s40,00$/)
    expect(result.current.quemFicouDeFora).toMatch(/Bruno/)
    act(() => result.current.escolherBarbeiro('1'))
    act(() => result.current.escolherHorario('10:30'))
    await waitFor(() => expect(result.current.resumo.total).toMatch(/^R\$\s40,00$/))
    expect(result.current.resumo.titulo).toMatch(/10:30–11:00 · Ana/)
    expect(result.current.podeConfirmar).toBe(true)
  })

  it('409 volta ao horário; repetir o mesmo pedido usa a mesma chave, pedido novo usa outra', async () => {
    const { pedidos, respostas } = preparar()
    let criado = false
    const { result } = renderizar(() => {
      criado = true
    })
    await preencher(result)
    act(() => result.current.escolherHorario('10:00'))

    respostas.push(problema(500, 'ERRO_INTERNO'))
    await act(() => result.current.confirmar())
    respostas.push(problema(409, 'HORARIO_INDISPONIVEL'))
    await act(() => result.current.confirmar())
    expect(pedidos[0]!.chave).toBe(pedidos[1]!.chave)
    expect(result.current.resumo.titulo).toBe('Escolha o horário')
    expect(result.current.podeConfirmar).toBe(false)

    act(() => result.current.escolherHorario('10:30'))
    await act(() => result.current.confirmar())
    expect(pedidos[2]!.chave).not.toBe(pedidos[0]!.chave)
    expect(pedidos[2]!.corpo).toMatchObject({
      unidadeId: 10,
      clienteId: 7,
      servicoIds: [1],
      encaixe: false,
      avulso: false,
    })
    expect(pedidos[2]!.corpo.barbeiroId).toBeUndefined()
    expect(criado).toBe(true)
  })

  it('limite do plano exige marcar avulso', async () => {
    preparar()
    servidor.use(
      http.get('/v1/unidades/10/disponibilidade', () =>
        json({ ...disponibilidade, cobertura: { servicos: [], limiteAtingido: true } }),
      ),
    )
    const { result } = renderizar()
    await preencher(result)
    act(() => result.current.escolherHorario('10:00'))
    expect(result.current.limiteAtingido).toBe(true)
    expect(result.current.podeConfirmar).toBe(false)
    act(() => result.current.setAvulso(true))
    expect(result.current.podeConfirmar).toBe(true)
  })

  it('CONFIRMACAO_NECESSARIA pede "Confirmo o encaixe"', async () => {
    const { respostas, pedidos } = preparar()
    const { result } = renderizar()
    await preencher(result)
    act(() => result.current.escolherHorario('10:00'))
    respostas.push(problema(422, 'CONFIRMACAO_NECESSARIA'))
    await act(() => result.current.confirmar())
    expect(result.current.precisaConfirmar).toBe(true)
    expect(result.current.podeConfirmar).toBe(false)
    act(() => result.current.setConfirmoEncaixe(true))
    expect(result.current.podeConfirmar).toBe(true)
    expect(pedidos).toHaveLength(1)
  })
})

describe('useNovoAgendamentoVM: regressões da revisão (PR #18)', () => {
  it('achado 1: trocar de cliente zera o "Agendar como avulso"', async () => {
    const { pedidos } = preparar()
    const outro: Esquemas['ClienteVisto'] = {
      id: 8,
      nome: 'Bruno Dias',
      telefone: '+5511912340000',
    }
    servidor.use(
      http.get('/v1/clientes', ({ request }) =>
        json({
          itens: [new URL(request.url).searchParams.get('busca') === 'Bru' ? outro : cliente],
          pagina: 0,
          tamanho: 8,
          total: 1,
        }),
      ),
      http.get('/v1/unidades/10/disponibilidade', ({ request }) => {
        const doCliente7 = new URL(request.url).searchParams.get('clienteId') === '7'
        return json({ ...disponibilidade, cobertura: { servicos: [], limiteAtingido: doCliente7 } })
      }),
    )
    const { result } = renderizar()
    act(() => result.current.setBusca('Die'))
    await waitFor(() => expect(result.current.resultados).toHaveLength(1))
    act(() => result.current.resultados[0]!.escolher())
    await waitFor(() => expect(result.current.servicos).toHaveLength(1))
    act(() => result.current.marcarServico('1'))
    await waitFor(() => expect(result.current.limiteAtingido).toBe(true))
    act(() => result.current.setAvulso(true))

    act(() => result.current.trocarCliente())
    act(() => result.current.setBusca('Bru'))
    await waitFor(() => expect(result.current.resultados[0]?.nome).toBe('Bruno Dias'))
    act(() => result.current.resultados[0]!.escolher())
    await waitFor(() => expect(result.current.limiteAtingido).toBe(false))
    await waitFor(() => expect(result.current.horarios).toHaveLength(2))
    act(() => result.current.escolherHorario('10:00'))
    await act(() => result.current.confirmar())
    expect(pedidos[0]!.corpo.avulso).toBe(false)
  })

  it('achado 2: a busca só vai à API a partir de 3 caracteres, como a API exige', async () => {
    preparar()
    const buscas: string[] = []
    servidor.use(
      http.get('/v1/clientes', ({ request }) => {
        buscas.push(new URL(request.url).searchParams.get('busca') ?? '')
        return json({ itens: [], pagina: 0, tamanho: 8, total: 0 })
      }),
    )
    const { result } = renderizar()
    act(() => result.current.setBusca('Di'))
    await new Promise((r) => setTimeout(r, 50))
    expect(buscas).toEqual([])
    expect(result.current.nenhumCliente).toBe(false)
    act(() => result.current.setBusca('Die'))
    await waitFor(() => expect(buscas).toEqual(['Die']))
  })

  it('achado 3: horário pré-preenchido que não está livre não deixa confirmar', async () => {
    preparar()
    const { result } = renderHook(
      () =>
        useNovoAgendamentoVM({
          unidadeId: 10,
          unidadeNome: 'Centro',
          dataInicial: DIA,
          encaixe: false,
          hora: '09:00',
          aoCriar: () => undefined,
        }),
      { wrapper: criarEmbrulho() },
    )
    await preencher(result)
    expect(result.current.podeConfirmar).toBe(false)
    act(() => result.current.escolherHorario('10:00'))
    expect(result.current.podeConfirmar).toBe(true)
  })
})

describe('useNovoAgendamentoVM: passos no celular', () => {
  it('cada passo só fica completo com o que pede, e o 409 volta ao horário', async () => {
    const { respostas } = preparar()
    const { result } = renderizar()
    expect(result.current.passosCompletos.slice(0, 2)).toEqual([false, false])
    await preencher(result)
    expect(result.current.passosCompletos).toEqual([true, true, true, false, false])
    act(() => result.current.escolherHorario('10:00'))
    expect(result.current.passosCompletos).toEqual([true, true, true, true, true])

    act(() => result.current.setPasso(4))
    respostas.push(problema(409, 'HORARIO_INDISPONIVEL'))
    await act(() => result.current.confirmar())
    expect(result.current.passo).toBe(3)
  })
})
