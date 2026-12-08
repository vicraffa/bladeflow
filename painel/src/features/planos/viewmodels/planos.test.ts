import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { json, problema, servidor } from '@/testes/servidor'
import type { Plano } from '../model/planos'
import { paraEnvio, schemaDoPlano, useEdicaoDePlanoVM, usePlanosVM } from './planos'

const servicos = [
  { id: 20, nome: 'Corte', ativo: true },
  { id: 21, nome: 'Barba', ativo: true },
  { id: 22, nome: 'Sobrancelha', ativo: false },
]

const plano: Plano = {
  id: 3,
  nome: 'Plano Mensal',
  preco: '89.90',
  duracaoMeses: 1,
  maxAgendamentosFuturos: 2,
  ativo: true,
  itens: [
    { servicoId: 20, nome: 'Corte', quantidadePorCiclo: 4 },
    { servicoId: 21, nome: 'Barba', quantidadePorCiclo: undefined },
  ],
}

const item = (parcial: Record<string, unknown>) => ({
  servicoId: 20,
  nome: 'Corte',
  inativo: false,
  incluido: true,
  ilimitado: false,
  quantidade: '4',
  ...parcial,
})

const valido = {
  nome: 'Plano',
  preco: '89,90',
  duracaoMeses: '1',
  maxAgendamentosFuturos: '2',
  itens: [item({})],
}

describe('schemaDoPlano e paraEnvio', () => {
  it('espelha a validação da API', () => {
    expect(schemaDoPlano.safeParse(valido).success).toBe(true)
    const erros = (dados: object) =>
      schemaDoPlano.safeParse({ ...valido, ...dados }).error?.issues.map((i) => i.message)
    expect(erros({ nome: ' ' })).toEqual(['Informe o nome (até 80 caracteres).'])
    expect(erros({ preco: '0' })).toEqual([
      'Informe um valor maior que zero, com até 2 casas, ex.: 89,90.',
    ])
    expect(erros({ duracaoMeses: '25' })).toEqual(['Informe de 1 a 24 meses.'])
    expect(erros({ maxAgendamentosFuturos: '0' })).toEqual(['Informe de 1 a 100.'])
    expect(erros({ itens: [item({ incluido: false })] })).toEqual(['Inclua pelo menos um serviço.'])
    expect(erros({ itens: [item({ quantidade: '101' })] })).toEqual([
      'De 1 a 100, ou marque ilimitado.',
    ])
    expect(erros({ itens: [item({ ilimitado: true, quantidade: '' })] })).toBeUndefined()
    expect(erros({ itens: [item({ inativo: true })] })).toEqual([
      'Serviço inativo: desmarque para salvar.',
    ])
  })

  it('envia só os marcados, com ilimitado nulo e o preço da API', () => {
    expect(
      paraEnvio({
        ...valido,
        nome: ' Plano Mensal ',
        itens: [
          item({}),
          item({ servicoId: 21, nome: 'Barba', ilimitado: true, quantidade: '' }),
          item({ servicoId: 22, nome: 'Outro', incluido: false }),
        ],
      }),
    ).toEqual({
      nome: 'Plano Mensal',
      preco: '89.90',
      duracaoMeses: 1,
      maxAgendamentosFuturos: 2,
      itens: [
        { servicoId: 20, quantidadePorCiclo: 4 },
        { servicoId: 21, quantidadePorCiclo: null },
      ],
    })
  })
})

describe('usePlanosVM', () => {
  it('linhas com preço, duração, serviços por ciclo e inativos sob demanda', async () => {
    const pedidos: (string | null)[] = []
    servidor.use(
      http.get('/v1/planos', ({ request }) => {
        pedidos.push(new URL(request.url).searchParams.get('incluirInativos'))
        return json([plano, { ...plano, id: 4, nome: 'Trimestral', duracaoMeses: 3, ativo: false }])
      }),
    )
    const { result } = renderHook(() => usePlanosVM(), { wrapper: criarEmbrulho('/planos') })
    await waitFor(() => expect(result.current.linhas).toHaveLength(2))
    expect(result.current.linhas[0]).toMatchObject({
      nome: 'Plano Mensal',
      duracao: '1 mês',
      servicos: 'Corte 4 · Barba ilimitado',
      maxFuturos: '2',
      ativo: true,
    })
    expect(result.current.linhas[0]!.preco.replace(/\s/g, ' ')).toBe('R$ 89,90')
    expect(result.current.linhas[1]!.duracao).toBe('3 meses')
    act(() => result.current.setMostrarInativos(true))
    await waitFor(() => expect(pedidos).toEqual(['false', 'true']))
  })
})

describe('useEdicaoDePlanoVM', () => {
  it('edição começa com os itens do plano; inativo só aparece se o plano tem', () => {
    const { result } = renderHook(() => useEdicaoDePlanoVM(plano, servicos, () => undefined), {
      wrapper: criarEmbrulho('/planos'),
    })
    expect(result.current.novo).toBe(false)
    expect(result.current.form.getValues('preco')).toBe('89,90')
    expect(result.current.form.getValues('itens')).toEqual([
      item({}),
      item({ servicoId: 21, nome: 'Barba', ilimitado: true, quantidade: '' }),
    ])
  })

  it('cria com o corpo da API e fecha', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.post('/v1/planos', async ({ request }) => {
        corpos.push(await request.json())
        return json(plano, 201)
      }),
    )
    let fechou = false
    const { result } = renderHook(() => useEdicaoDePlanoVM(null, servicos, () => (fechou = true)), {
      wrapper: criarEmbrulho('/planos'),
    })
    expect(result.current.form.getValues('itens').map((i) => i.servicoId)).toEqual([20, 21])
    act(() => {
      result.current.form.setValue('nome', 'Plano Barba')
      result.current.form.setValue('preco', '59,90')
      result.current.form.setValue('itens.1.incluido', true)
      result.current.form.setValue('itens.1.ilimitado', true)
    })
    await act(() => result.current.salvar())
    expect(corpos).toEqual([
      {
        nome: 'Plano Barba',
        preco: '59.90',
        duracaoMeses: 1,
        maxAgendamentosFuturos: 2,
        itens: [{ servicoId: 21, quantidadePorCiclo: null }],
      },
    ])
    expect(fechou).toBe(true)
  })

  it('erro de campo da API vai para o formulário', async () => {
    servidor.use(
      http.put('/v1/planos/3', () =>
        problema(400, 'VALIDACAO', { erros: [{ campo: 'nome', mensagem: 'Nome já usado.' }] }),
      ),
    )
    const { result } = renderHook(() => useEdicaoDePlanoVM(plano, servicos, () => undefined), {
      wrapper: criarEmbrulho('/planos'),
    })
    await act(() => result.current.salvar())
    expect(result.current.form.formState.errors.nome?.message).toBe('Nome já usado.')
  })

  it('inativar pede confirmação; o segundo clique inativa', async () => {
    const chamadas: string[] = []
    servidor.use(
      http.post('/v1/planos/3/inativacao', () => {
        chamadas.push('inativar')
        return json({ ...plano, ativo: false })
      }),
    )
    const { result } = renderHook(() => useEdicaoDePlanoVM(plano, servicos, () => undefined), {
      wrapper: criarEmbrulho('/planos'),
    })
    await act(() => result.current.alternarSituacao())
    expect(result.current.confirmaInativacao).toBe(true)
    expect(chamadas).toEqual([])
    await act(() => result.current.alternarSituacao())
    expect(chamadas).toEqual(['inativar'])
  })
})
