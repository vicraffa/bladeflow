import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { json, problema, servidor } from '@/testes/servidor'
import { ESPERA_DA_BUSCA_MS, useClientesVM } from './useClientesVM'
import { useDadosDoClienteVM, useFichaVM } from './useFichaVM'

const cliente = (id: number, parcial: Record<string, unknown> = {}) => ({
  id,
  usuarioId: 100 + id,
  nome: `Cliente ${id}`,
  telefone: '+5511987654321',
  acessoAoApp: true,
  assinatura: null,
  ultimoAtendimento: null,
  proximoAgendamento: null,
  ...parcial,
})

describe('useClientesVM', () => {
  it('linhas com assinatura, sem acesso ao app, datas e paginação; filtro e página da URL', async () => {
    const pedidos: URL[] = []
    servidor.use(
      http.get('/v1/clientes', ({ request }) => {
        pedidos.push(new URL(request.url))
        return json({
          itens: [
            cliente(1, {
              assinatura: {
                id: 9,
                situacao: 'A_VENCER',
                planoNome: 'Plano Mensal',
                validoAte: '2027-01-03',
              },
              ultimoAtendimento: '2026-12-01T13:00:00Z',
              proximoAgendamento: '2026-12-10T17:30:00Z',
            }),
            cliente(2, {
              acessoAoApp: false,
              assinatura: {
                id: 3,
                situacao: 'EXPIRADA',
                planoNome: 'Plano',
                validoAte: '2026-11-30',
              },
            }),
          ],
          pagina: 1,
          tamanho: 20,
          total: 41,
        })
      }),
    )
    const { result } = renderHook(() => useClientesVM(), {
      wrapper: criarEmbrulho('/clientes?assinatura=COM&pagina=1'),
    })
    await waitFor(() => expect(result.current.linhas).toHaveLength(2))
    expect(result.current.linhas[0]).toMatchObject({
      nome: 'Cliente 1',
      telefone: '(11) 98765-4321',
      assinatura: 'Plano Mensal · Ativa · até 03/01/2027',
      semAcessoAoApp: false,
      ultimoAtendimento: '01/12/2026 10:00',
      proximoAgendamento: '10/12/2026 14:30',
      linkDaFicha: '/clientes/1',
    })
    expect(result.current.linhas[1]).toMatchObject({
      assinatura: 'Plano · Expirada em 30/11/2026',
      semAcessoAoApp: true,
    })
    expect(result.current.filtro).toBe('COM')
    expect(result.current.total).toBe('41 clientes')
    expect(result.current.paginacao.texto).toBe('Página 2 de 3')
    expect(pedidos[0]!.searchParams.get('assinatura')).toBe('COM')
    expect(pedidos[0]!.searchParams.get('pagina')).toBe('1')
    expect(pedidos[0]!.searchParams.has('busca')).toBe(false)
  })

  it('busca espera a pausa, ignora menos de 3 caracteres e volta para a primeira página', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    const buscas: (string | null)[] = []
    servidor.use(
      http.get('/v1/clientes', ({ request }) => {
        const u = new URL(request.url)
        buscas.push(u.searchParams.get('busca'))
        return json({
          itens: [],
          pagina: Number(u.searchParams.get('pagina')),
          tamanho: 20,
          total: 0,
        })
      }),
    )
    const { result } = renderHook(() => useClientesVM(), {
      wrapper: criarEmbrulho('/clientes?pagina=2'),
    })
    await waitFor(() => expect(buscas).toHaveLength(1))

    act(() => result.current.setTexto('jo'))
    expect(result.current.ajudaDaBusca).toBe('Digite pelo menos 3 letras ou números.')
    await act(() => vi.advanceTimersByTimeAsync(ESPERA_DA_BUSCA_MS * 2))
    expect(buscas).toEqual([null])

    act(() => result.current.setTexto('joão'))
    expect(result.current.ajudaDaBusca).toBeUndefined()
    await act(() => vi.advanceTimersByTimeAsync(ESPERA_DA_BUSCA_MS + 10))
    await waitFor(() => expect(buscas).toContain('joão'))
    expect(result.current.paginacao.texto).toBe('Página 1 de 1')
    expect(result.current.vazio).toBe('Nenhum cliente encontrado.')
    vi.useRealTimers()
  })
})

const ficha = {
  id: 5,
  usuarioId: 50,
  nome: 'Maria Souza',
  telefone: '+5511912345678',
  acessoAoApp: false,
  observacoes: 'Prefere máquina 2',
}

const ciclo = {
  id: 70,
  numero: 2,
  inicio: '2026-12-04',
  fim: '2027-01-04',
  validoAte: '2027-01-03',
  precoPago: '99.90',
  saldos: [
    { servicoId: 1, nome: 'Corte', total: 4, reservado: 1, usado: 2, disponivel: 2 },
    { servicoId: 2, nome: 'Barba', total: null, reservado: 0, usado: 3, disponivel: null },
  ],
  pagamento: {
    id: 800,
    forma: 'PIX',
    valor: '99.90',
    gorjeta: '5.00',
    registradoEm: '2026-12-04T13:00:00Z',
  },
}

describe('useFichaVM', () => {
  it('cabeçalho, assinatura com saldos, ciclos com pagamento e histórico paginado', async () => {
    const paginas: string[] = []
    servidor.use(
      http.get('/v1/clientes/5', () => json(ficha)),
      http.get('/v1/clientes/5/assinatura', () =>
        json({
          id: 9,
          clienteId: 5,
          planoNome: 'Plano Mensal',
          maxAgendamentosFuturos: 3,
          status: 'ATIVA',
          situacao: 'A_VENCER',
          validoAte: '2027-01-03',
          cicloAtual: ciclo,
          cicloFuturo: null,
        }),
      ),
      http.get('/v1/assinaturas/9/ciclos', () =>
        json([
          ciclo,
          {
            ...ciclo,
            id: 69,
            numero: 1,
            inicio: '2026-11-04',
            validoAte: '2026-12-03',
            pagamento: null,
          },
        ]),
      ),
      http.get('/v1/clientes/5/agendamentos', ({ request }) => {
        paginas.push(new URL(request.url).searchParams.get('pagina') ?? '')
        return json({
          itens: [
            {
              id: 31,
              unidadeNome: 'Centro',
              barbeiroNome: 'Ana',
              inicio: '2026-12-01T13:00:00Z',
              fim: '2026-12-01T13:30:00Z',
              status: 'CONCLUIDO',
              itens: [
                { servicoId: 1, nome: 'Corte', preco: '40.00', duracaoMinutos: 30, coberto: true },
              ],
              total: '40.00',
            },
          ],
          pagina: 0,
          tamanho: 10,
          total: 11,
        })
      }),
    )
    const { result } = renderHook(() => useFichaVM(5), { wrapper: criarEmbrulho('/clientes/5') })
    await waitFor(() => expect(result.current.ciclos.linhas).toHaveLength(2))
    await waitFor(() => expect(result.current.atendimentos.linhas).toHaveLength(1))
    expect(result.current.cabecalho).toEqual({
      nome: 'Maria Souza',
      telefone: '(11) 91234-5678',
      semAcessoAoApp: true,
    })
    expect(result.current.assinatura).toMatchObject({
      existe: true,
      plano: 'Plano Mensal',
      situacao: 'Ativa · até 03/01/2027',
      ciclo: 'Ciclo 2 · 04/12/2026 a 03/01/2027',
    })
    expect(result.current.assinatura.saldos.map((s) => s.resumo.join(' · '))).toEqual([
      '2 usados · 1 reservado · 2 de 4 disponíveis',
      '3 usados · 0 reservados · Ilimitado · até 3 agendamentos futuros',
    ])
    expect(result.current.ciclos.linhas.map((l) => l.pagamento.replace(/\s/g, ' '))).toEqual([
      'Pix · R$ 5,00 de gorjeta',
      'Sem pagamento registrado',
    ])
    expect(result.current.atendimentos.linhas[0]).toMatchObject({
      data: '01/12/2026 10:00–10:30',
      barbeiroUnidade: 'Ana · Centro',
      status: 'Concluído',
      link: '/agenda/31',
    })
    expect(result.current.atendimentos.paginacao.texto).toBe('Página 1 de 2')
    act(() => result.current.atendimentos.paginacao.proxima?.())
    await waitFor(() => expect(paginas).toContain('1'))
  })

  it('sem assinatura (404) não busca ciclos; ficha inexistente vira "não encontrado"', async () => {
    let ciclosPedidos = 0
    servidor.use(
      http.get('/v1/clientes/5', () => json(ficha)),
      http.get('/v1/clientes/6', () => problema(404, 'NAO_ENCONTRADO')),
      http.get('/v1/clientes/:id/assinatura', () => problema(404, 'NAO_ENCONTRADO')),
      http.get('/v1/clientes/:id/agendamentos', () =>
        json({ itens: [], pagina: 0, tamanho: 10, total: 0 }),
      ),
      http.get('/v1/assinaturas/:id/ciclos', () => {
        ciclosPedidos++
        return json([])
      }),
    )
    const { result } = renderHook(() => useFichaVM(5), { wrapper: criarEmbrulho('/clientes/5') })
    await waitFor(() => expect(result.current.assinatura.carregando).toBe(false))
    expect(result.current.assinatura.existe).toBe(false)
    expect(result.current.assinatura.erro).toBe(false)
    expect(result.current.ciclos.visivel).toBe(false)
    expect(ciclosPedidos).toBe(0)

    const outro = renderHook(() => useFichaVM(6), { wrapper: criarEmbrulho('/clientes/6') })
    await waitFor(() => expect(outro.result.current.naoEncontrado).toBe(true))
  })
})

describe('useDadosDoClienteVM', () => {
  it('salva só quando mudou e manda nome e observações limpos', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.patch('/v1/clientes/5', async ({ request }) => {
        corpos.push(await request.json())
        return new Response(null, { status: 204 })
      }),
    )
    const { result } = renderHook(() => useDadosDoClienteVM(ficha), {
      wrapper: criarEmbrulho('/clientes/5'),
    })
    expect(result.current.podeSalvar).toBe(false)
    expect(result.current.acesso).toBe('Sem acesso ao app (cadastrado pela recepção)')

    act(() => result.current.setObservacoes('  Corte baixo  '))
    expect(result.current.podeSalvar).toBe(true)
    await act(() => result.current.salvar())
    expect(corpos).toEqual([{ nome: 'Maria Souza', observacoes: 'Corte baixo' }])
  })

  it('nome vazio e observações longas bloqueiam o envio', () => {
    const { result } = renderHook(() => useDadosDoClienteVM(ficha), {
      wrapper: criarEmbrulho('/clientes/5'),
    })
    act(() => result.current.setNome('   '))
    expect(result.current.erroDoNome).toBe('Informe o nome (até 120 caracteres).')
    expect(result.current.podeSalvar).toBe(false)
    act(() => {
      result.current.setNome('Maria')
      result.current.setObservacoes('x'.repeat(501))
    })
    expect(result.current.erroDasObservacoes).toBe('Escreva até 500 caracteres.')
    expect(result.current.podeSalvar).toBe(false)
  })
})
