import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, problema, servidor } from '@/testes/servidor'
import { useDetalheVM } from './useDetalheVM'

function comResposta(resposta: () => Response) {
  servidor.use(
    http.get('/v1/agendamentos/5', resposta),
    http.get('/v1/unidades', () => json([exemplos.unidadeCentro])),
    http.get('/v1/me', () => json(exemplos.atendente)),
  )
  return renderHook(() => useDetalheVM(5, () => undefined), { wrapper: criarEmbrulho() })
}

describe('useDetalheVM: achado 5 (PR #18)', () => {
  it('404 mostra "não encontrado"', async () => {
    const { result } = comResposta(() => problema(404, 'NAO_ENCONTRADO'))
    await waitFor(() => expect(result.current.naoEncontrado).toBe(true))
    expect(result.current.erro).toBe(false)
  })

  it('outro erro mostra a falha com "tentar de novo", e não "não encontrado"', async () => {
    const { result } = comResposta(() => problema(500, 'ERRO_INTERNO'))
    await waitFor(() => expect(result.current.erro).toBe(true))
    expect(result.current.naoEncontrado).toBe(false)
  })
})

describe('useDetalheVM: correção do NAO_ATUALIZADO para cancelado pelo cliente (P35)', () => {
  const naoAtualizado = {
    id: 5,
    unidadeId: 10,
    clienteNome: 'Diego Rocha',
    barbeiroId: 1,
    barbeiroNome: 'Ana',
    inicio: '2026-12-01T13:00:00Z',
    fim: '2026-12-01T13:30:00Z',
    status: 'NAO_ATUALIZADO',
    itens: [{ servicoId: 1, nome: 'Corte', preco: '40.00', duracaoMinutos: 30, coberto: true }],
    valorDevido: '0.00',
    quitado: true,
  }

  function preparar(me: typeof exemplos.admin | typeof exemplos.atendente) {
    const corpos: unknown[] = []
    servidor.use(
      http.get('/v1/agendamentos/5', () => json(naoAtualizado)),
      http.get('/v1/unidades', () => json([exemplos.unidadeCentro])),
      http.get('/v1/me', () => json(me)),
      http.patch('/v1/agendamentos/5/status', async ({ request }) => {
        corpos.push(await request.json())
        return json({ ...naoAtualizado, status: 'CANCELADO' })
      }),
    )
    const r = renderHook(() => useDetalheVM(5, () => undefined), { wrapper: criarEmbrulho() })
    return { ...r, corpos }
  }

  it('o ADMIN pode devolver o crédito mesmo assim', async () => {
    const { result, corpos } = preparar(exemplos.admin)
    await waitFor(() => expect(result.current.pronto).toBe(true))
    await waitFor(() => expect(result.current.correcao?.podeDevolverMesmoAssim).toBe(false))
    act(() => result.current.correcao!.escolher('CLIENTE'))
    await waitFor(() => expect(result.current.correcao!.podeDevolverMesmoAssim).toBe(true))
    act(() => result.current.correcao!.setDevolverMesmoAssim(true))
    await act(() => result.current.correcao!.salvar())
    expect(corpos[0]).toEqual({ status: 'CANCELADO', motivo: 'CLIENTE', devolverMesmoAssim: true })
  })

  it('a atendente não vê a opção e não envia', async () => {
    const { result, corpos } = preparar(exemplos.atendente)
    await waitFor(() => expect(result.current.pronto).toBe(true))
    act(() => result.current.correcao!.escolher('CLIENTE'))
    expect(result.current.correcao!.podeDevolverMesmoAssim).toBe(false)
    await act(() => result.current.correcao!.salvar())
    expect(corpos[0]).toEqual({ status: 'CANCELADO', motivo: 'CLIENTE' })
  })
})
