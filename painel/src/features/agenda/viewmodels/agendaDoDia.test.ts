import { renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, servidor } from '@/testes/servidor'
import { useAgendaDoDiaVM } from './useAgendaDoDiaVM'

describe('useAgendaDoDiaVM: regressões (PR #18)', () => {
  it('com "Todas as unidades" e mais de uma unidade, pede a escolha e não mostra a primeira', async () => {
    let agendaPedida = false
    servidor.use(
      http.get('/v1/unidades', () => json([exemplos.unidadeCentro, exemplos.unidadeNorte])),
      http.get('/v1/agenda', () => {
        agendaPedida = true
        return json([])
      }),
      http.get('/v1/agenda/grade', () => json({ funcionamento: [], barbeiros: [] })),
    )
    const { result } = renderHook(() => useAgendaDoDiaVM(), { wrapper: criarEmbrulho('/agenda') })
    await waitFor(() => expect(result.current.escolhaAUnidade).toBe(true))
    expect(result.current.unidadeId).toBeNull()
    expect(agendaPedida).toBe(false)
  })

  it('com uma unidade só, usa ela', async () => {
    servidor.use(
      http.get('/v1/unidades', () => json([exemplos.unidadeCentro])),
      http.get('/v1/agenda', () => json([])),
      http.get('/v1/agenda/grade', () => json({ funcionamento: [], barbeiros: [] })),
    )
    const { result } = renderHook(() => useAgendaDoDiaVM(), { wrapper: criarEmbrulho('/agenda') })
    await waitFor(() => expect(result.current.unidadeId).toBe(exemplos.unidadeCentro.id))
    expect(result.current.escolhaAUnidade).toBe(false)
  })
})
