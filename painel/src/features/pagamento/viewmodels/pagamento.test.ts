import type { Esquemas } from '@bladeflow/api-client'
import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, problema, servidor } from '@/testes/servidor'
import { usePagamentoDoDetalheVM } from './usePagamentoDoDetalheVM'
import { useRegistrarPagamentoVM, validarDesconto } from './useRegistrarPagamentoVM'

const concluido: Esquemas['AgendamentoResposta'] = {
  id: 5,
  unidadeId: 10,
  unidadeNome: 'Centro',
  clienteNome: 'Diego Rocha',
  barbeiroId: 1,
  barbeiroNome: 'Ana',
  inicio: '2026-12-01T13:00:00Z',
  fim: '2026-12-01T13:45:00Z',
  status: 'CONCLUIDO',
  itens: [
    { servicoId: 1, nome: 'Corte', preco: '40.00', duracaoMinutos: 30, coberto: false },
    { servicoId: 2, nome: 'Barba', preco: '25.00', duracaoMinutos: 15, coberto: true },
  ],
  total: '40.00',
  desconto: '0.00',
  valorDevido: '40.00',
  quitado: false,
}

const NUMERO = /\s/g
const sem = (texto: string) => texto.replace(NUMERO, ' ')

describe('desconto antes de enviar (P39)', () => {
  it('vai de 0 à soma dos avulsos; desconto total só o ADMIN', () => {
    expect(validarDesconto('10', '40.00', false)).toEqual({ valor: '10.00' })
    expect(validarDesconto('40,01', '40.00', true).erro).toMatch(/vai até/)
    expect(validarDesconto('40', '40.00', false).erro).toMatch(/administrador/)
    expect(validarDesconto('40', '40.00', true)).toEqual({ valor: '40.00' })
    expect(validarDesconto('dez', '40.00', true).erro).toMatch(/Digite/)
  })
})

describe('useRegistrarPagamentoVM', () => {
  function preparar(agendamento = concluido, me = exemplos.atendente) {
    const pedidos: { chave: string | null; corpo: unknown }[] = []
    const respostas: Response[] = []
    servidor.use(
      http.get('/v1/agendamentos/5', () => json(agendamento)),
      http.get('/v1/me', () => json(me)),
      http.post('/v1/agendamentos/5/pagamentos', async ({ request }) => {
        pedidos.push({
          chave: request.headers.get('Idempotency-Key'),
          corpo: await request.json(),
        })
        return respostas.shift() ?? json({ id: 70 }, 201)
      }),
    )
    let fechou = false
    const r = renderHook(
      () =>
        useRegistrarPagamentoVM(5, () => {
          fechou = true
        }),
      { wrapper: criarEmbrulho() },
    )
    return { ...r, pedidos, respostas, fechou: () => fechou }
  }

  it('cobra o valor devido, soma a gorjeta no total e repete a mesma chave depois de uma falha', async () => {
    const { result, pedidos, respostas, fechou } = preparar()
    await waitFor(() => expect(sem(result.current.valorACobrar)).toBe('R$ 40,00'))
    expect(result.current.itens.map((i) => i.detalhe)).toEqual([
      'Avulso',
      'Coberto pela assinatura',
    ])
    act(() => result.current.escolherForma('PIX'))
    act(() => result.current.setGorjeta('5,5'))
    expect(sem(result.current.totalRecebido)).toBe('R$ 45,50')

    respostas.push(problema(500, 'ERRO_INTERNO'))
    await act(() => result.current.registrar())
    expect(fechou()).toBe(false)
    await act(() => result.current.registrar())
    expect(fechou()).toBe(true)
    expect(pedidos).toHaveLength(2)
    expect(pedidos[0]!.chave).toBeTruthy()
    expect(pedidos[1]!.chave).toBe(pedidos[0]!.chave)
    expect(pedidos[1]!.corpo).toEqual({ forma: 'PIX', gorjeta: '5.50' })
  })

  it('gorjeta inválida não deixa registrar', async () => {
    const { result } = preparar()
    await waitFor(() => expect(result.current.podeRegistrar).toBe(true))
    act(() => result.current.setGorjeta('cinco'))
    expect(result.current.erroDaGorjeta).toBeTruthy()
    expect(result.current.podeRegistrar).toBe(false)
  })

  it('sem valor devido não há pagamento', async () => {
    const { result } = preparar({ ...concluido, valorDevido: '0.00', desconto: '40.00' })
    await waitFor(() => expect(result.current.nadaACobrar).toBe(true))
    expect(result.current.podeRegistrar).toBe(false)
  })

  it('aplica desconto pelo link; desconto total da atendente é barrado antes de enviar', async () => {
    const descontos: unknown[] = []
    const { result } = preparar()
    servidor.use(
      http.put('/v1/agendamentos/5/desconto', async ({ request }) => {
        descontos.push(await request.json())
        return new Response(null, { status: 204 })
      }),
    )
    await waitFor(() => expect(result.current.podeRegistrar).toBe(true))
    act(() => result.current.abrirDesconto())
    act(() => result.current.setValorDoDesconto('40'))
    expect(result.current.erroDoDesconto).toMatch(/administrador/)
    expect(result.current.podeAplicarDesconto).toBe(false)
    act(() => result.current.setValorDoDesconto('10'))
    act(() => result.current.setMotivoDoDesconto('Cliente fiel'))
    await act(() => result.current.aplicarDesconto())
    expect(descontos).toEqual([{ desconto: '10.00', motivoDesconto: 'Cliente fiel' }])
    expect(result.current.descontoAberto).toBe(false)
  })
})

describe('usePagamentoDoDetalheVM', () => {
  const pago: Esquemas['PagamentoResposta'] = {
    id: 70,
    agendamentoId: 5,
    valor: '40.00',
    gorjeta: '0.00',
    forma: 'DINHEIRO',
    registradoEm: '2026-12-01T14:00:00Z',
    registradoPorNome: 'Bia Souza',
    correcoes: [],
  }
  const anulado: Esquemas['PagamentoResposta'] = {
    ...pago,
    id: 69,
    forma: 'PIX',
    anuladoEm: '2026-12-01T13:50:00Z',
    anuladoPorNome: 'Ana Paula',
    motivoAnulacao: 'Forma errada',
  }

  function preparar(pagamentos: Esquemas['PagamentoResposta'][]) {
    const correcoes: unknown[] = []
    const anulacoes: unknown[] = []
    servidor.use(
      http.get('/v1/agendamentos/5/pagamentos', () => json(pagamentos)),
      http.get('/v1/me', () => json(exemplos.atendente)),
      http.patch('/v1/pagamentos/70', async ({ request }) => {
        correcoes.push(await request.json())
        return json(pago)
      }),
      http.post('/v1/pagamentos/70/anulacao', async ({ request }) => {
        anulacoes.push(await request.json())
        return json(pago)
      }),
    )
    const a = { ...concluido, quitado: true }
    const r = renderHook(() => usePagamentoDoDetalheVM(a), { wrapper: criarEmbrulho() })
    return { ...r, correcoes, anulacoes }
  }

  it('mostra o válido com o autor e o anulado riscado no histórico', async () => {
    const { result } = preparar([pago, anulado])
    await waitFor(() => expect(result.current.valido).not.toBeNull())
    expect(sem(result.current.valido!.titulo)).toBe('Pago no Dinheiro · R$ 40,00')
    expect(result.current.valido!.detalhe).toMatch(/^Registrado por Bia Souza/)
    expect(result.current.historico).toHaveLength(1)
    expect(result.current.historico[0]).toMatchObject({ riscado: true })
    expect(result.current.historico[0]!.detalhe).toBe('Por Ana Paula. Motivo: Forma errada')
  })

  it('correção envia só o que mudou e exige motivo (P28)', async () => {
    const { result, correcoes } = preparar([pago])
    await waitFor(() => expect(result.current.abrirCorrecao).toBeDefined())
    act(() => result.current.abrirCorrecao!())
    expect(result.current.correcao.podeSalvar).toBe(false)
    act(() => result.current.correcao.escolherForma('CARTAO'))
    act(() => result.current.correcao.setGorjeta('3'))
    expect(result.current.correcao.podeSalvar).toBe(false)
    act(() => result.current.correcao.setMotivo('ab'))
    expect(result.current.correcao.podeSalvar).toBe(false)
    act(() => result.current.correcao.setMotivo('Cliente pagou no cartão'))
    expect(result.current.correcao.podeSalvar).toBe(true)
    await act(() => result.current.correcao.salvar())
    expect(correcoes).toEqual([
      { motivo: 'Cliente pagou no cartão', forma: 'CARTAO', gorjeta: '3.00' },
    ])
  })

  it('anulação exige motivo; pagamento do ciclo não se anula', async () => {
    const { result, anulacoes } = preparar([pago])
    await waitFor(() => expect(result.current.abrirAnulacao).toBeDefined())
    act(() => result.current.abrirAnulacao!())
    expect(result.current.anulacao.podeAnular).toBe(false)
    act(() => result.current.anulacao.setMotivo('Lançado em dobro'))
    await act(() => result.current.anulacao.anular())
    expect(anulacoes).toEqual([{ motivo: 'Lançado em dobro' }])

    const ciclo = preparar([{ ...pago, cicloId: 3 }])
    await waitFor(() => expect(ciclo.result.current.valido).not.toBeNull())
    expect(ciclo.result.current.abrirAnulacao).toBeUndefined()
    act(() => ciclo.result.current.abrirCorrecao!())
    expect(ciclo.result.current.correcao.soFormaEGorjeta).toBe(true)
  })
})
