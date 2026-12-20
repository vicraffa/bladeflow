// Visões Semana e Mês na tela real: período pedido à API, contagens e o clique que abre o Dia.
import { screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderizarApp } from '@/testes/renderizar'
import { exemplos, json, servidor, sessaoCom } from '@/testes/servidor'

function ag(id: number, barbeiroId: number | undefined, nome: string | undefined, inicio: string) {
  return {
    id,
    barbeiroId,
    barbeiroNome: nome,
    unidadeId: 10,
    clienteNome: 'Cliente',
    inicio,
    fim: inicio,
    status: 'AGENDADO' as const,
  }
}

function comAgenda(pedidos: string[]) {
  sessaoCom(exemplos.atendente)
  servidor.use(
    http.get('/v1/barbeiros', () =>
      json([
        { id: 1, nome: 'Ana', unidadeId: 10, ativo: true, servicos: [] },
        { id: 2, nome: 'Bruno', unidadeId: 10, ativo: true, servicos: [] },
      ]),
    ),
    http.get('/v1/agenda', ({ request }) => {
      const url = new URL(request.url)
      pedidos.push(`${url.searchParams.get('inicio')}..${url.searchParams.get('fim')}`)
      return json([
        ag(1, 1, 'Ana', '2026-12-14T10:00:00-03:00'),
        ag(2, 1, 'Ana', '2026-12-14T11:00:00-03:00'),
        ag(3, 2, 'Bruno', '2026-12-16T10:00:00-03:00'),
        ag(4, undefined, undefined, '2026-12-16T15:00:00-03:00'),
        { ...ag(5, 2, 'Bruno', '2026-12-17T10:00:00-03:00'), status: 'CANCELADO' as const },
      ])
    }),
  )
}

describe('Agenda: Semana', () => {
  it('pede a semana inteira e mostra a contagem por barbeiro e por dia', async () => {
    const pedidos: string[] = []
    comAgenda(pedidos)
    renderizarApp('/agenda?visao=semana&data=2026-12-16&unidade=10')
    const tabela = await screen.findByRole('table')
    expect(pedidos).toContain('2026-12-14..2026-12-20')
    expect(screen.getByRole('heading', { name: '14 a 20 de dezembro' })).toBeInTheDocument()
    expect(screen.getAllByText('4 agendamentos · Centro').length).toBeGreaterThan(0)
    const linhas = within(tabela).getAllByRole('row')
    expect(linhas.map((l) => l.textContent)).toEqual([
      'BarbeiroSeg 14Ter 15Qua 16Qui 17Sex 18Sáb 19Dom 20Total',
      'Ana2——————2',
      'Bruno——1————1',
      'Sem barbeiro——1————1',
      'Total2—2————4',
    ])
  })

  it('o clique na célula abre o Dia com o barbeiro', async () => {
    comAgenda([])
    const { usuario, roteador } = renderizarApp('/agenda?visao=semana&data=2026-12-16&unidade=10')
    await usuario.click(
      await screen.findByRole('button', {
        name: 'Abrir Quarta-feira, 16 de dezembro de Bruno: 1 agendamento',
      }),
    )
    await waitFor(() => {
      const busca = new URLSearchParams(roteador.state.location.search)
      expect(busca.get('visao')).toBeNull()
      expect(busca.get('data')).toBe('2026-12-16')
      expect(busca.get('barbeiro')).toBe('2')
      expect(busca.get('unidade')).toBe('10')
    })
  })

  // Regressão (Codex no #37): no celular, Semana e Mês ficavam sem Encaixe e Novo, que só
  // existiam no cabeçalho do desktop. Os botões flutuantes ("Novo" e "Encaixe") são os do celular.
  it.each(['semana', 'mes'])(
    'no celular, %s tem os botões flutuantes Novo e Encaixe',
    async (visao) => {
      comAgenda([])
      const { usuario } = renderizarApp(`/agenda?visao=${visao}&data=2026-12-16&unidade=10`)
      const novo = await screen.findByRole('button', { name: 'Novo' })
      // "Encaixe" aparece no cabeçalho do desktop e no flutuante do celular.
      expect(screen.getAllByRole('button', { name: 'Encaixe' })).toHaveLength(2)
      await usuario.click(novo)
      expect(await screen.findByRole('dialog', { name: 'Novo agendamento' })).toBeInTheDocument()
    },
  )

  it('as setas andam uma semana', async () => {
    comAgenda([])
    const { usuario, roteador } = renderizarApp('/agenda?visao=semana&data=2026-12-16&unidade=10')
    await screen.findByRole('table')
    await usuario.click(screen.getAllByRole('button', { name: 'Próxima semana' })[0]!)
    expect(new URLSearchParams(roteador.state.location.search).get('data')).toBe('2026-12-23')
  })
})

describe('Agenda: Mês', () => {
  it('pede o mês inteiro; o dia mostra o total e os barbeiros, e o clique abre o Dia', async () => {
    const pedidos: string[] = []
    comAgenda(pedidos)
    const { usuario, roteador } = renderizarApp('/agenda?visao=mes&data=2026-12-16&unidade=10')
    expect(await screen.findByRole('heading', { name: 'Dezembro de 2026' })).toBeInTheDocument()
    const dia = (
      await screen.findAllByRole('button', {
        name: 'Abrir Quarta-feira, 16 de dezembro: 2 agendamentos',
      })
    )[0]!
    expect(pedidos).toContain('2026-12-01..2026-12-31')
    expect(within(dia).getByText('Bruno')).toBeInTheDocument()
    expect(within(dia).getByText('Sem barbeiro')).toBeInTheDocument()
    await usuario.click(dia)
    await waitFor(() => {
      const busca = new URLSearchParams(roteador.state.location.search)
      expect(busca.get('visao')).toBeNull()
      expect(busca.get('data')).toBe('2026-12-16')
      expect(busca.get('barbeiro')).toBeNull()
    })
  })

  it('o seletor troca a visão e mantém a data', async () => {
    comAgenda([])
    const { usuario, roteador } = renderizarApp('/agenda?visao=mes&data=2026-12-16&unidade=10')
    await screen.findByRole('heading', { name: 'Dezembro de 2026' })
    await usuario.click(screen.getAllByRole('button', { name: 'Semana', pressed: false })[0]!)
    const busca = new URLSearchParams(roteador.state.location.search)
    expect(busca.get('visao')).toBe('semana')
    expect(busca.get('data')).toBe('2026-12-16')
  })
})
