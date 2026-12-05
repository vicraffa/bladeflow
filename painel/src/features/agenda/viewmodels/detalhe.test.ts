import { renderHook, waitFor } from '@testing-library/react'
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
