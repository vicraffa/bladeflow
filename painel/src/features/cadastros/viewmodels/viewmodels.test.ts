import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, servidor } from '@/testes/servidor'
import { resumoDaSemana, validarSemana } from '../model/semana'
import { useBarbeirosVM } from './barbeiros'
import { useEdicaoDeSemanaVM } from './comum'
import { useServicosVM } from './servicos'
import { useUnidadesVM } from './unidades'

describe('semana (regras espelhadas da API)', () => {
  const linha = (diaSemana: number, inicio: string, fim: string) => ({
    chave: `${diaSemana}${inicio}`,
    diaSemana,
    inicio,
    fim,
  })

  it('aceita intervalos encostados e recusa sobrepostos', () => {
    expect(validarSemana([linha(1, '09:00', '12:00'), linha(1, '12:00', '18:00')])).toBeNull()
    expect(validarSemana([linha(1, '09:00', '12:15'), linha(1, '12:00', '18:00')])).toBe(
      'Há intervalos sobrepostos no mesmo dia.',
    )
  })

  it('recusa fora da grade de 15 min e fim antes do início', () => {
    expect(validarSemana([linha(1, '09:10', '12:00')])).toMatch(/15 em 15/)
    expect(validarSemana([linha(1, '12:00', '09:00')])).toMatch(/depois do início/)
  })

  it('resume dias seguidos com os mesmos horários', () => {
    const semana = [1, 2, 3, 4, 5].map((d) => ({ diaSemana: d, inicio: '09:00', fim: '19:00' }))
    semana.push({ diaSemana: 6, inicio: '09:00', fim: '14:00' })
    expect(resumoDaSemana(semana)).toBe('Seg a Sex 09:00–19:00 · Sáb 09:00–14:00')
    expect(resumoDaSemana([])).toBe('Sem horários')
  })
})

describe('ViewModels', () => {
  it('useEdicaoDeSemanaVM: adiciona continuando do último intervalo e valida antes de enviar', () => {
    const { result } = renderHook(() =>
      useEdicaoDeSemanaVM([{ diaSemana: 1, inicio: '09:00', fim: '12:00' }]),
    )
    act(() => result.current.adicionar(1))
    const segunda = result.current.dias[0]?.linhas ?? []
    expect(segunda.map((l) => [l.inicio, l.fim])).toEqual([
      ['09:00', '12:00'],
      ['12:00', ''],
    ])
    let enviado: unknown
    act(() => {
      enviado = result.current.paraEnvio()
    })
    expect(enviado).toBeNull()
    expect(result.current.erro).toBe('Informe o início e o fim de cada intervalo.')
    act(() => result.current.mudar(segunda[1]!.chave, 'fim', '18:00'))
    act(() => {
      enviado = result.current.paraEnvio()
    })
    expect(enviado).toEqual([
      { diaSemana: 1, inicio: '09:00', fim: '12:00' },
      { diaSemana: 1, inicio: '12:00', fim: '18:00' },
    ])
  })

  it('useServicosVM: pede inativos só quando marcado e formata preço e duração', async () => {
    const consultas: string[] = []
    servidor.use(
      http.get('/v1/servicos', ({ request }) => {
        consultas.push(new URL(request.url).searchParams.get('incluirInativos') ?? '')
        return json([{ ...exemplos.corte, duracaoMinutos: 90 }])
      }),
    )
    const { result } = renderHook(() => useServicosVM(), { wrapper: criarEmbrulho() })
    await waitFor(() => expect(result.current.linhas).toHaveLength(1))
    expect(result.current.linhas[0]).toMatchObject({ duracao: '1 h 30 min', preco: 'R$ 45,00' })
    act(() => result.current.setMostrarInativos(true))
    await waitFor(() => expect(consultas).toEqual(['false', 'true']))
  })

  // Regressão: a lista mostrava o telefone cru (+551133334444).
  it('useUnidadesVM: mostra o telefone no formato brasileiro', async () => {
    servidor.use(http.get('/v1/unidades', () => json([exemplos.unidadeCentro])))
    const { result } = renderHook(() => useUnidadesVM(), { wrapper: criarEmbrulho() })
    await waitFor(() => expect(result.current.linhas).toHaveLength(1))
    expect(result.current.linhas[0]?.telefone).toBe('(11) 98765-4321')
  })

  it('useBarbeirosVM: usa a unidade da URL e mostra o nome da unidade', async () => {
    servidor.use(
      http.get('/v1/unidades', () => json([exemplos.unidadeCentro])),
      http.get('/v1/barbeiros', () =>
        json([{ id: 1, nome: 'Ana', unidadeId: 10, ativo: false, servicos: [] }]),
      ),
    )
    const { result } = renderHook(() => useBarbeirosVM(), {
      wrapper: criarEmbrulho('/cadastros/barbeiros?unidade=10'),
    })
    await waitFor(() => expect(result.current.linhas[0]?.unidade).toBe('Centro'))
    expect(result.current.linhas[0]).toMatchObject({
      servicos: 'Nenhum serviço',
      ativo: false,
      link: '/cadastros/barbeiros/1?unidade=10',
    })
  })
})
