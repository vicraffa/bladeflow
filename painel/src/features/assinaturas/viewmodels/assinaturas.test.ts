import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, problema, servidor, sessaoCom } from '@/testes/servidor'
import type { Assinatura } from '../model/assinaturas'
import { acoesPossiveis, useAcoesDaAssinatura } from './useAcoesDaAssinatura'
import { useAssinaturasVM } from './useAssinaturasVM'

const ciclo = (numero: number, inicio: string, fim: string, validoAte: string) => ({
  id: 700 + numero,
  numero,
  inicio,
  fim,
  validoAte,
  precoPago: '89.90',
  saldos: [],
  pagamento: {
    id: 900 + numero,
    forma: 'PIX' as const,
    valor: '89.90',
    gorjeta: '0.00',
    registradoEm: '2026-12-04T13:00:00Z',
  },
})

const assinatura = (parcial: Partial<Assinatura> = {}): Assinatura => ({
  id: 9,
  clienteId: 5,
  clienteNome: 'Rafael Souza',
  planoId: 3,
  planoNome: 'Plano Mensal',
  maxAgendamentosFuturos: 2,
  status: 'ATIVA',
  situacao: 'VENCE_AMANHA',
  dataBase: '2026-11-08',
  validoAte: '2026-12-07',
  cicloAtual: ciclo(1, '2026-11-08', '2026-12-08', '2026-12-07'),
  cicloFuturo: undefined,
  ...parcial,
})

const plano = {
  id: 3,
  nome: 'Plano Mensal',
  preco: '99.90',
  duracaoMeses: 1,
  maxAgendamentosFuturos: 2,
  ativo: true,
  itens: [],
}

describe('acoesPossiveis', () => {
  it('renovar some com ciclo futuro, cancelamento agendado ou cancelada; cancelar e desfazer se alternam', () => {
    expect(acoesPossiveis(assinatura())).toMatchObject({
      renovar: true,
      cancelar: true,
      desfazer: false,
    })
    expect(
      acoesPossiveis(
        assinatura({ cicloFuturo: ciclo(2, '2026-12-08', '2027-01-08', '2027-01-07') }),
      ),
    ).toMatchObject({ renovar: false, motivoSemRenovar: 'Já há um ciclo futuro pago.' })
    expect(
      acoesPossiveis(assinatura({ cancelamentoAgendadoEm: '2026-12-01T10:00:00Z' })),
    ).toMatchObject({
      renovar: false,
      cancelar: false,
      desfazer: true,
    })
    expect(acoesPossiveis(assinatura({ status: 'CANCELADA' }))).toMatchObject({
      renovar: false,
      cancelar: false,
    })
    expect(acoesPossiveis(assinatura({ status: 'EXPIRADA' }))).toMatchObject({
      renovar: true,
      cancelar: false,
    })
  })
})

describe('useAssinaturasVM', () => {
  it('aba da URL, situação com o ciclo futuro, e a atendente não vê ações', async () => {
    sessaoCom(exemplos.atendente)
    const filtros: (string | null)[] = []
    servidor.use(
      http.get('/v1/assinaturas', ({ request }) => {
        filtros.push(new URL(request.url).searchParams.get('filtro'))
        return json([
          assinatura(),
          assinatura({
            id: 10,
            situacao: 'RENOVADA',
            cicloFuturo: ciclo(2, '2026-12-08', '2027-01-08', '2027-01-07'),
          }),
        ])
      }),
    )
    const { result } = renderHook(() => useAssinaturasVM(), {
      wrapper: criarEmbrulho('/assinaturas?filtro=vencendo'),
    })
    await waitFor(() => expect(result.current.linhas).toHaveLength(2))
    await waitFor(() => expect(result.current.acoes.ehAdmin).toBe(false))
    expect(result.current.aba).toBe('VENCENDO')
    expect(filtros[0]).toBe('VENCENDO')
    expect(result.current.linhas[0]).toMatchObject({
      cliente: 'Rafael Souza',
      linkDoCliente: '/clientes/5',
      ciclo: 'Ciclo 1 · 08/11/2026 a 07/12/2026',
      situacao: 'Vence amanhã',
      destaque: true,
    })
    expect(result.current.linhas[1]!.situacao).toBe('Renovada · ciclo 2 pago')
  })

  it('renovar: próximo número de ciclo, unidade do topo, mesma chave ao repetir o mesmo pedido', async () => {
    sessaoCom(exemplos.admin)
    const pedidos: { chave: string | null; corpo: unknown }[] = []
    let falhar = true
    servidor.use(
      http.get('/v1/assinaturas', () => json([assinatura()])),
      http.get('/v1/planos', () => json([plano])),
      http.post('/v1/assinaturas/9/renovacao', async ({ request }) => {
        pedidos.push({ chave: request.headers.get('Idempotency-Key'), corpo: await request.json() })
        if (falhar) {
          falhar = false
          return problema(500, 'ERRO_INTERNO')
        }
        return json(assinatura({ situacao: 'RENOVADA' }), 201)
      }),
    )
    const { result } = renderHook(() => useAssinaturasVM(), {
      wrapper: criarEmbrulho('/assinaturas?unidade=11'),
    })
    await waitFor(() => expect(result.current.linhas).toHaveLength(1))
    await waitFor(() => expect(result.current.acoes.ehAdmin).toBe(true))
    act(() => result.current.renovar('9'))
    const r = () => result.current.acoes.renovacao
    await waitFor(() => expect(r().preco.replace(/\s/g, ' ')).toBe('R$ 99,90'))
    expect(r().aberto).toBe(true)
    expect(r().inicio).toBe('O novo ciclo começa em 08/12/2026, no fim do ciclo atual.')
    expect(r().unidade).toBe('11')
    act(() => r().escolherForma('CARTAO'))
    expect(r().rotuloDoBotao.replace(/\s/g, ' ')).toBe('Renovar e receber R$ 99,90 no Cartão')

    await act(() => r().confirmar())
    expect(r().aberto).toBe(true)
    await act(() => r().confirmar())
    expect(r().aberto).toBe(false)
    expect(pedidos.map((p) => p.corpo)).toEqual([
      { numeroCiclo: 2, unidadeId: 11, forma: 'CARTAO' },
      { numeroCiclo: 2, unidadeId: 11, forma: 'CARTAO' },
    ])
    expect(pedidos[0]!.chave).toBeTruthy()
    expect(pedidos[1]!.chave).toBe(pedidos[0]!.chave)
  })

  it('cancelar no fim do ciclo e desfazer', async () => {
    sessaoCom(exemplos.admin)
    const chamadas: string[] = []
    servidor.use(
      http.get('/v1/assinaturas', () => json([assinatura()])),
      http.post('/v1/assinaturas/9/cancelamento', () => {
        chamadas.push('cancelar')
        return new Response(null, { status: 204 })
      }),
      http.delete('/v1/assinaturas/9/cancelamento', () => {
        chamadas.push('desfazer')
        return new Response(null, { status: 204 })
      }),
    )
    const { result } = renderHook(() => useAssinaturasVM(), {
      wrapper: criarEmbrulho('/assinaturas'),
    })
    await waitFor(() => expect(result.current.linhas).toHaveLength(1))
    act(() => result.current.cancelar('9'))
    expect(result.current.acoes.cancelamento.efeito).toBe(
      'A assinatura continua valendo até 07/12/2026. Depois disso, termina, sem reembolso. Até lá, dá para desfazer.',
    )
    await act(() => result.current.acoes.cancelamento.confirmar())
    expect(result.current.acoes.cancelamento.aberto).toBe(false)
    await act(() => result.current.acoes.desfazer(9))
    expect(chamadas).toEqual(['cancelar', 'desfazer'])
  })
})

describe('useAcoesDaAssinatura', () => {
  it('contratar: só planos ativos, unidade única já escolhida e o pedido com a chave', async () => {
    sessaoCom(exemplos.admin)
    const corpos: unknown[] = []
    servidor.use(
      http.get('/v1/unidades', () =>
        json([exemplos.unidadeCentro, { ...exemplos.unidadeNorte, ativa: false }]),
      ),
      http.get('/v1/planos', () =>
        json([plano, { ...plano, id: 4, nome: 'Antigo', ativo: false }]),
      ),
      http.post('/v1/assinaturas', async ({ request }) => {
        expect(request.headers.get('Idempotency-Key')).toBeTruthy()
        corpos.push(await request.json())
        return json(assinatura(), 201)
      }),
    )
    const { result } = renderHook(() => useAcoesDaAssinatura(), {
      wrapper: criarEmbrulho('/clientes/5'),
    })
    await waitFor(() => expect(result.current.ehAdmin).toBe(true))
    act(() => result.current.abrirContratacao(5, 'Rafael Souza'))
    await waitFor(() => expect(result.current.contratacao.planos).toHaveLength(1))
    expect(result.current.contratacao.unidade).toBe('10')
    expect(result.current.contratacao.podeConfirmar).toBe(false)
    act(() => result.current.contratacao.escolherPlano('3'))
    act(() => result.current.contratacao.escolherForma('PIX'))
    await act(() => result.current.contratacao.confirmar())
    expect(corpos).toEqual([{ clienteId: 5, planoId: 3, unidadeId: 10, forma: 'PIX' }])
    expect(result.current.contratacao.aberto).toBe(false)
  })

  it('renovar expirada começa hoje', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/planos', () => json([{ ...plano, ativo: false }])))
    const { result } = renderHook(() => useAcoesDaAssinatura(), {
      wrapper: criarEmbrulho('/clientes/5'),
    })
    const a = assinatura({ status: 'EXPIRADA', situacao: 'EXPIRADA', cicloAtual: undefined })
    act(() => result.current.abrirRenovacao(a, ciclo(3, '2026-10-01', '2026-11-01', '2026-10-31')))
    await waitFor(() => expect(result.current.renovacao.preco).not.toBe(''))
    expect(result.current.renovacao.inicio).toBe(
      'A assinatura venceu: o novo ciclo começa hoje e a data base passa a ser hoje.',
    )
    expect(result.current.renovacao.subtitulo).toBe('Rafael Souza · Plano Mensal · ciclo 4')
  })

  it('corrigir o pagamento do ciclo: só forma e gorjeta, com motivo obrigatório', async () => {
    sessaoCom(exemplos.admin)
    const corpos: unknown[] = []
    servidor.use(
      http.patch('/v1/pagamentos/901', async ({ request }) => {
        corpos.push(await request.json())
        return json({})
      }),
    )
    const { result } = renderHook(() => useAcoesDaAssinatura(), {
      wrapper: criarEmbrulho('/clientes/5'),
    })
    act(() => result.current.abrirCorrecao(ciclo(1, '2026-11-08', '2026-12-08', '2026-12-07')))
    const c = () => result.current.correcao
    expect(c().soFormaEGorjeta).toBe(true)
    expect(result.current.subtituloDaCorrecao).toBe('Pagamento do ciclo 1')
    act(() => c().escolherForma('DINHEIRO'))
    expect(c().podeSalvar).toBe(false)
    act(() => c().setMotivo('Pagou em dinheiro'))
    expect(c().podeSalvar).toBe(true)
    await act(() => c().salvar())
    expect(corpos).toEqual([{ forma: 'DINHEIRO', motivo: 'Pagou em dinheiro' }])
    expect(c().aberto).toBe(false)
  })
})
