import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import type { Esquemas } from '@bladeflow/api-client'
import { criarEmbrulho } from '@/testes/renderizar'
import { json, servidor } from '@/testes/servidor'
import { detalheSoLeitura, useMinhaAgendaVM } from './useMinhaAgendaVM'

const DIA = '2027-01-04'

const agendamento: Esquemas['AgendamentoResposta'] = {
  id: 5,
  unidadeId: 1,
  unidadeNome: 'Centro',
  clienteId: 7,
  clienteNome: 'Diego Rocha',
  barbeiroId: 3,
  barbeiroNome: 'Ana',
  inicio: `${DIA}T13:00:00Z`,
  fim: `${DIA}T13:30:00Z`,
  status: 'AGENDADO',
  itens: [{ servicoId: 20, nome: 'Corte', duracaoMinutos: 30, preco: '45.00', coberto: false }],
  valorDevido: '45.00',
}

const grade: Esquemas['GradeResposta'] = {
  data: DIA,
  funcionamento: [{ inicio: '09:00', fim: '19:00' }],
  barbeiros: [
    {
      id: 3,
      nome: 'Ana',
      expediente: [{ inicio: '09:00', fim: '12:00' }],
      bloqueios: [{ inicio: `${DIA}T14:00:00Z`, fim: `${DIA}T15:00:00Z`, motivo: 'Médico' }],
    },
  ],
}

describe('useMinhaAgendaVM', () => {
  it('monta a lista do próprio dia com atendimento, livre e bloqueio, sem unidade', async () => {
    const pedidos: string[] = []
    servidor.use(
      http.get('/v1/me/grade', ({ request }) => {
        pedidos.push(request.url)
        return json(grade)
      }),
      http.get('/v1/agenda', ({ request }) => {
        pedidos.push(request.url)
        return json([agendamento])
      }),
    )
    const { result } = renderHook(() => useMinhaAgendaVM(), {
      wrapper: criarEmbrulho(`/minha-agenda?data=${DIA}`),
    })
    await waitFor(() => expect(result.current.carregando).toBe(false))
    expect(result.current.resumo).toBe('1 atendimento')
    expect(result.current.semExpediente).toBe(false)
    const tipos = result.current.itens.map((i) => i.tipo)
    expect(tipos).toContain('agendamento')
    expect(tipos).toContain('bloqueio')
    expect(pedidos.some((u) => u.includes('unidadeId'))).toBe(false)

    act(() => result.current.abrir('5'))
    expect(result.current.agendamentoAberto).toBe(5)
    act(() => result.current.fechar())
    expect(result.current.agendamentoAberto).toBeNull()
  })

  it('sem expediente nem atendimentos: aviso de dia sem expediente', async () => {
    servidor.use(
      http.get('/v1/me/grade', () => json({ data: DIA, funcionamento: [], barbeiros: [] })),
      http.get('/v1/agenda', () => json([])),
    )
    const { result } = renderHook(() => useMinhaAgendaVM(), {
      wrapper: criarEmbrulho(`/minha-agenda?data=${DIA}`),
    })
    await waitFor(() => expect(result.current.carregando).toBe(false))
    expect(result.current.semExpediente).toBe(true)
  })
})

describe('detalheSoLeitura', () => {
  it('sem telefone e com o pagamento resumido', () => {
    const d = detalheSoLeitura(
      {
        ...agendamento,
        status: 'CONCLUIDO',
        clienteTelefone: '+5511912345678',
        pagamento: { forma: 'PIX', valor: '45.00', registradoEm: `${DIA}T14:00:00Z` },
      } as Esquemas['AgendamentoResposta'],
      new Date(`${DIA}T15:00:00Z`),
    )
    expect(d.cliente).toBe('Diego Rocha')
    expect(d.dadosDoCliente.detalhe).toBe('')
    expect(d.pagamento?.titulo.replace(/\s/g, ' ')).toBe('Pago no Pix · R$ 45,00')
    expect(d.ajudaDoAtendimento).toContain('Só consulta')
  })
})
