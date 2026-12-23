import type { Esquemas } from '@bladeflow/api-client'
import { dataCivilEmSaoPaulo, formatarDiaCurto, formatarHora } from '@bladeflow/dominio'
import { http } from 'msw'
import { fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library'
import { iniciarSessao } from '@/lib/sessao'
import { exemplos, json, problema, rota, servidor, sessao } from '@/testes/servidor'

const HORA = 60 * 60 * 1000

/** Instante daqui a `horas` horas, em minutos redondos. */
function daqui(horas: number): string {
  const ms = Math.floor((Date.now() + horas * HORA) / 60_000) * 60_000
  return new Date(ms).toISOString()
}

/** Como o app escreve um instante no meio da frase: `qua, 23/12, às 14:00`. */
function curto(iso: string): string {
  return `${formatarDiaCurto(dataCivilEmSaoPaulo(iso))}, às ${formatarHora(iso)}`
}

function agendamento(
  extras: Partial<Esquemas['AgendamentoResposta']> = {},
): Esquemas['AgendamentoResposta'] {
  const inicio = extras.inicio ?? daqui(26)
  return {
    id: 99,
    unidadeId: 10,
    unidadeNome: 'Centro',
    barbeiroId: 2,
    barbeiroNome: 'Pedro',
    inicio,
    fim: new Date(Date.parse(inicio) + 45 * 60_000).toISOString(),
    status: 'AGENDADO',
    itens: [
      { servicoId: 20, nome: 'Corte', preco: '45.00', coberto: false },
      { servicoId: 21, nome: 'Barba', preco: '25.00', coberto: true },
    ],
    total: '70.00',
    valorDevido: '45.00',
    ...extras,
  }
}

const centro: Esquemas['UnidadeResposta'] = {
  id: 10,
  nome: 'Centro',
  ativa: true,
  antecedenciaCancelamentoHoras: 2,
}

function pagina(itens: Esquemas['AgendamentoResposta'][], total = itens.length, n = 0) {
  return json({ itens, pagina: n, tamanho: 20, total })
}

/** Cliente logado; o agendamento dado aparece nos próximos e no detalhe. */
async function abrirLogado(a: Esquemas['AgendamentoResposta'], unidade = centro) {
  let atual = a
  const cancelamentos: number[] = []
  servidor.use(
    http.get(rota('/v1/me'), () => json(exemplos.cliente)),
    http.get(rota('/v1/me/agendamentos'), () => pagina(atual.status === 'AGENDADO' ? [atual] : [])),
    http.get(rota('/v1/me/agendamentos/:id'), () => json(atual)),
    http.get(rota('/v1/unidades'), () => json([unidade])),
  )
  await iniciarSessao(sessao(1))
  await renderRouter('app', { initialUrl: '/' })
  return {
    cancelamentos,
    /** Responde ao cancelamento com o que a API decidiu sobre o crédito. */
    aoCancelar(devolveCredito: boolean) {
      servidor.use(
        http.post(rota('/v1/me/agendamentos/:id/cancelamento'), ({ params }) => {
          cancelamentos.push(Number(params.id))
          atual = {
            ...atual,
            status: 'CANCELADO',
            motivoCancelamento: 'CLIENTE',
            origemCancelamento: 'APP',
            canceladoEm: new Date().toISOString(),
          }
          return json({ agendamento: atual, dentroDoPrazo: devolveCredito, devolveCredito })
        }),
      )
    },
  }
}

async function tocar(nome: string) {
  await fireEvent.press(await screen.findByRole('button', { name: nome }))
}

async function abrirODetalhe() {
  await fireEvent.press(await screen.findByText('Corte e Barba'))
  await screen.findByRole('header', { name: 'Seu agendamento' })
}

describe('detalhe e cancelamento', () => {
  it('dentro do prazo: avisa até quando o crédito volta, cancela e confirma a devolução', async () => {
    const a = agendamento({ inicio: daqui(26) })
    const api = await abrirLogado(a)
    api.aoCancelar(true)
    await abrirODetalhe()

    expect(screen.getByText('Agendado')).toBeOnTheScreen()
    expect(screen.getByText('Coberto pela assinatura')).toBeOnTheScreen()
    // O preço do corte e o total a pagar na barbearia.
    expect(screen.getAllByText('R$ 45,00')).toHaveLength(2)

    await tocar('Cancelar agendamento')
    const limite = new Date(Date.parse(a.inicio ?? '') - 2 * HORA).toISOString()
    expect(
      screen.getByText(
        `Cancelando até ${curto(limite)}, o crédito da assinatura volta para você. Depois disso, o crédito não volta.`,
      ),
    ).toBeOnTheScreen()
    await tocar('Sim, cancelar')

    expect(await screen.findByRole('header', { name: 'Agendamento cancelado' })).toBeOnTheScreen()
    expect(screen.getByText('O crédito da assinatura voltou para você.')).toBeOnTheScreen()
    expect(screen.queryByText('A pagar na barbearia')).not.toBeOnTheScreen()
    expect(screen.getByText(/^Cancelado por você em /)).toBeOnTheScreen()
    expect(api.cancelamentos).toEqual([99])

    await tocar('Voltar para o início')
    expect(await screen.findByText('Você não tem agendamentos marcados.')).toBeOnTheScreen()
  })

  it('fora do prazo: avisa que o crédito não volta e mostra o que a API decidiu', async () => {
    const a = agendamento({ inicio: daqui(3) })
    const api = await abrirLogado(a, { ...centro, antecedenciaCancelamentoHoras: 24 })
    api.aoCancelar(false)
    await abrirODetalhe()

    await tocar('Cancelar agendamento')
    const limite = new Date(Date.parse(a.inicio ?? '') - 24 * HORA).toISOString()
    expect(
      screen.getByText(
        `O prazo para o crédito da assinatura voltar acabou ${curto(limite)}. Se cancelar agora, o crédito não volta.`,
      ),
    ).toBeOnTheScreen()
    await tocar('Sim, cancelar')

    expect(
      await screen.findByText(
        'O crédito da assinatura não voltou, porque o cancelamento foi depois do prazo da unidade.',
      ),
    ).toBeOnTheScreen()
  })

  it('sem crédito de assinatura, não fala de prazo nem de devolução', async () => {
    const api = await abrirLogado(
      agendamento({
        itens: [{ servicoId: 20, nome: 'Corte', preco: '45.00', coberto: false }],
      }),
    )
    api.aoCancelar(true)
    await fireEvent.press(await screen.findByText('Corte'))
    await tocar('Cancelar agendamento')

    expect(screen.getByText('Cancelar este agendamento?')).toBeOnTheScreen()
    expect(screen.queryByText(/crédito/)).not.toBeOnTheScreen()
    await tocar('Sim, cancelar')
    expect(await screen.findByRole('header', { name: 'Agendamento cancelado' })).toBeOnTheScreen()
    expect(screen.queryByText(/crédito/)).not.toBeOnTheScreen()
  })

  it('desistir fecha a confirmação sem chamar a API', async () => {
    const api = await abrirLogado(agendamento())
    api.aoCancelar(true)
    await abrirODetalhe()
    await tocar('Cancelar agendamento')
    await tocar('Não, manter')

    expect(screen.queryByText('Cancelar este agendamento?')).not.toBeOnTheScreen()
    expect(screen.getByRole('button', { name: 'Cancelar agendamento' })).toBeOnTheScreen()
    expect(api.cancelamentos).toEqual([])
  })

  it('se o horário começou na hora de confirmar, explica e tira o botão de cancelar', async () => {
    await abrirLogado(agendamento())
    servidor.use(
      http.post(rota('/v1/me/agendamentos/:id/cancelamento'), () => problema(422, 'JA_COMECOU')),
    )
    await abrirODetalhe()
    await tocar('Cancelar agendamento')
    await tocar('Sim, cancelar')

    expect(
      await screen.findByText(
        'O horário já começou. Depois do início, só a barbearia pode cancelar.',
      ),
    ).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Cancelar agendamento' })).not.toBeOnTheScreen()
    expect(screen.queryByText('Cancelar este agendamento?')).not.toBeOnTheScreen()
  })

  it('se o agendamento já foi finalizado por outro caminho, explica e mostra a situação nova', async () => {
    let atual = agendamento()
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos'), () => pagina([agendamento()])),
      http.get(rota('/v1/me/agendamentos/:id'), () => json(atual)),
      http.get(rota('/v1/unidades'), () => json([centro])),
      http.post(rota('/v1/me/agendamentos/:id/cancelamento'), () => {
        atual = { ...atual, status: 'NAO_COMPARECEU' }
        return problema(422, 'STATUS_INVALIDO')
      }),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/' })
    await abrirODetalhe()
    await tocar('Cancelar agendamento')
    await tocar('Sim, cancelar')

    expect(
      await screen.findByText('Este agendamento já foi finalizado e não pode mais ser cancelado.'),
    ).toBeOnTheScreen()
    expect(await screen.findByText('Não compareceu')).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Cancelar agendamento' })).not.toBeOnTheScreen()
  })

  it('depois do início, não oferece cancelar', async () => {
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos/:id'), () => json(agendamento({ inicio: daqui(-0.25) }))),
      http.get(rota('/v1/unidades'), () => json([centro])),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/agendamento/99' })

    expect(
      await screen.findByText('Depois do início do horário, só a barbearia pode cancelar.'),
    ).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Cancelar agendamento' })).not.toBeOnTheScreen()
  })

  it('cancelado pela barbearia aparece assim, sem botão de cancelar', async () => {
    const canceladoEm = daqui(-5)
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos/:id'), () =>
        json(agendamento({ status: 'CANCELADO', motivoCancelamento: 'BARBEARIA', canceladoEm })),
      ),
      http.get(rota('/v1/unidades'), () => json([centro])),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/agendamento/99' })

    expect(
      await screen.findByText(`Cancelado pela barbearia em ${curto(canceladoEm)}`),
    ).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Cancelar agendamento' })).not.toBeOnTheScreen()
  })

  it('o agendamento de outra conta (404) aparece como não encontrado', async () => {
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos/:id'), () => problema(404, 'NAO_ENCONTRADO')),
      http.get(rota('/v1/unidades'), () => json([centro])),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/agendamento/5' })

    expect(await screen.findByText('Este agendamento não foi encontrado.')).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Tentar de novo' })).not.toBeOnTheScreen()
  })
})

describe('histórico', () => {
  it('lista os anteriores de página em página e abre o detalhe', async () => {
    const anteriores = Array.from({ length: 21 }, (_, n) =>
      agendamento({
        id: 200 + n,
        inicio: daqui(-24 * (n + 1)),
        status: 'CONCLUIDO',
        itens: [{ servicoId: 20, nome: `Corte ${n + 1}`, preco: '45.00', coberto: false }],
      }),
    )
    const paginas: (string | null)[] = []
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos'), ({ request }) => {
        const url = new URL(request.url)
        if (url.searchParams.get('periodo') !== 'HISTORICO') return json(exemplos.semAgendamentos)
        const n = Number(url.searchParams.get('pagina') ?? 0)
        paginas.push(url.searchParams.get('pagina'))
        return pagina(anteriores.slice(n * 20, n * 20 + 20), anteriores.length, n)
      }),
      http.get(rota('/v1/me/agendamentos/:id'), ({ params }) =>
        json(anteriores.find((a) => a.id === Number(params.id))),
      ),
      http.get(rota('/v1/unidades'), () => json([centro])),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/' })

    await tocar('Ver agendamentos anteriores')
    expect(await screen.findByText('Corte 20')).toBeOnTheScreen()
    expect(screen.queryByText('Corte 21')).not.toBeOnTheScreen()

    await tocar('Carregar mais')
    expect(await screen.findByText('Corte 21')).toBeOnTheScreen()
    await waitFor(() =>
      expect(screen.queryByRole('button', { name: 'Carregar mais' })).not.toBeOnTheScreen(),
    )
    expect(paginas).toEqual(['0', '1'])

    await fireEvent.press(screen.getByText('Corte 21'))
    expect(await screen.findByRole('header', { name: 'Seu agendamento' })).toBeOnTheScreen()
    expect(screen.getByText('Concluído')).toBeOnTheScreen()
    expect(screen.getByText('Valor do atendimento')).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: 'Cancelar agendamento' })).not.toBeOnTheScreen()
  })

  it('sem anteriores, diz que ainda não há', async () => {
    servidor.use(
      http.get(rota('/v1/me'), () => json(exemplos.cliente)),
      http.get(rota('/v1/me/agendamentos'), () => json(exemplos.semAgendamentos)),
    )
    await iniciarSessao(sessao(1))
    await renderRouter('app', { initialUrl: '/historico' })

    expect(await screen.findByText('Você ainda não tem agendamentos anteriores.')).toBeOnTheScreen()
  })
})
