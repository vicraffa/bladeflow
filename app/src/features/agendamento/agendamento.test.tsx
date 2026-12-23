import type { Esquemas } from '@bladeflow/api-client'
import { formatarDiaCurto, hojeEmSaoPaulo, somarDias } from '@bladeflow/dominio'
import { http, HttpResponse } from 'msw'
import { act, fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library'
import { iniciarSessao } from '@/lib/sessao'
import { INTERVALO_DA_CONFERENCIA_MS } from '@/lib/useHojeEmSaoPaulo'
import { exemplos, json, problema, rota, servidor, sessao } from '@/testes/servidor'

const hoje = hojeEmSaoPaulo()
const as = (hora: string) => `${hoje}T${hora}:00-03:00`

const centro: Esquemas['UnidadeResposta'] = {
  id: 10,
  nome: 'Centro',
  endereco: 'Rua A, 100',
  ativa: true,
}
const corte: Esquemas['ServicoResposta'] = {
  id: 20,
  nome: 'Corte',
  duracaoMinutos: 30,
  ativo: true,
}
const barba: Esquemas['ServicoResposta'] = {
  id: 21,
  nome: 'Barba',
  duracaoMinutos: 15,
  ativo: true,
}
const joao: Esquemas['BarbeiroResposta'] = {
  id: 1,
  nome: 'João',
  unidadeId: 10,
  ativo: true,
  servicos: [
    { servicoId: 20, nome: 'Corte', duracaoMinutos: 30, preco: '50.00' },
    { servicoId: 21, nome: 'Barba', duracaoMinutos: 15, preco: '30.00' },
  ],
}
const pedro: Esquemas['BarbeiroResposta'] = {
  id: 2,
  nome: 'Pedro',
  unidadeId: 10,
  ativo: true,
  servicos: [
    { servicoId: 20, nome: 'Corte', duracaoMinutos: 30, preco: '45.00' },
    { servicoId: 21, nome: 'Barba', duracaoMinutos: 15, preco: '25.00' },
  ],
}

function disponibilidade(
  extras: Partial<Esquemas['DisponibilidadeResposta']> = {},
): Esquemas['DisponibilidadeResposta'] {
  return {
    data: hoje,
    duracaoMinutos: 45,
    horarios: [
      { inicio: as('14:00'), barbeiroIds: [1, 2], aPartirDe: '70.00' },
      { inicio: as('14:15'), barbeiroIds: [1], aPartirDe: '80.00' },
    ],
    barbeiros: [],
    deFora: [],
    ...extras,
  }
}

function agendamento(
  extras: Partial<Esquemas['AgendamentoResposta']> = {},
): Esquemas['AgendamentoResposta'] {
  return {
    id: 99,
    unidadeId: 10,
    unidadeNome: 'Centro',
    barbeiroId: 2,
    barbeiroNome: 'Pedro',
    inicio: as('14:00'),
    fim: as('14:45'),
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

/** Cliente logado com o catálogo de exemplo e, por padrão, sem agendamentos. */
async function abrirLogado(proximos: Esquemas['AgendamentoResposta'][] = []) {
  servidor.use(
    http.get(rota('/v1/me'), () => json(exemplos.cliente)),
    http.get(rota('/v1/me/agendamentos'), () =>
      json({ itens: proximos, pagina: 0, tamanho: 20, total: proximos.length }),
    ),
    http.get(rota('/v1/unidades'), () => json([centro])),
    http.get(rota('/v1/servicos'), () => json([corte, barba])),
    http.get(rota('/v1/barbeiros'), () => json([joao, pedro])),
  )
  await iniciarSessao(sessao(1))
  return renderRouter('app', { initialUrl: '/' })
}

async function tocar(nome: string) {
  await fireEvent.press(screen.getByRole('button', { name: nome }))
}

async function escolher(papel: 'radio' | 'checkbox', nome: string) {
  await fireEvent.press(await screen.findByRole(papel, { name: nome }))
}

/** Do início até o resumo: Centro, Corte + Barba, o barbeiro dado e 14:00 de hoje. */
async function irAteOResumo(barbeiro: string) {
  await tocar('Agendar horário')
  await escolher('radio', 'Centro')
  await escolher('checkbox', 'Corte')
  await escolher('checkbox', 'Barba')
  await tocar('Continuar')
  await escolher('radio', barbeiro)
  await fireEvent.press(await screen.findByRole('button', { name: '14:00' }))
  await screen.findByRole('header', { name: 'Confira o agendamento' })
}

describe('início', () => {
  it('mostra os próximos agendamentos, com o aviso de quem aguarda a barbearia', async () => {
    await abrirLogado([
      agendamento(),
      agendamento({ id: 100, status: 'NAO_ATUALIZADO', barbeiroNome: undefined }),
    ])

    expect(await screen.findByText('Olá, Carlos Lima')).toBeOnTheScreen()
    expect(screen.getAllByText('Corte e Barba')).toHaveLength(2)
    expect(screen.getByText('Centro · Pedro')).toBeOnTheScreen()
    expect(screen.getByText('Agendado')).toBeOnTheScreen()
    expect(screen.getByText('Aguardando confirmação da barbearia')).toBeOnTheScreen()
    expect(screen.getByText('Centro · Barbeiro a definir pela barbearia')).toBeOnTheScreen()
  })

  it('sem agendamentos, diz que não há nenhum', async () => {
    await abrirLogado()
    expect(await screen.findByText('Você não tem agendamentos marcados.')).toBeOnTheScreen()
  })
})

describe('agendar', () => {
  it('se as unidades não carregam, mostra o erro e deixa tentar de novo', async () => {
    let fora = true
    await abrirLogado()
    servidor.use(
      http.get(rota('/v1/unidades'), () => (fora ? problema(503, 'INDISPONIVEL') : json([centro]))),
    )
    await screen.findByText('Olá, Carlos Lima')
    await tocar('Agendar horário')

    // O TanStack Query repete duas vezes um 5xx antes de mostrar o erro (sem espera nos testes).
    expect(
      await screen.findByText('Não foi possível carregar. Verifique a conexão.'),
    ).toBeOnTheScreen()
    expect(screen.queryByText('Nenhuma unidade disponível agora.')).not.toBeOnTheScreen()
    fora = false
    await tocar('Tentar de novo')
    expect(await screen.findByRole('radio', { name: 'Centro' })).toBeOnTheScreen()
  })

  it('com "Qualquer um", mostra a cobertura e o "a partir de", envia sem barbeiro e confirma', async () => {
    const pedidos: { corpo: unknown; chave: string | null }[] = []
    const consultas: URL[] = []
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), ({ request }) => {
        consultas.push(new URL(request.url))
        return json(
          disponibilidade({
            cobertura: {
              servicos: [
                { servicoId: 20, coberto: false },
                { servicoId: 21, coberto: true, disponivel: 3 },
              ],
              limiteAtingido: false,
            },
          }),
        )
      }),
      http.post(rota('/v1/agendamentos'), async ({ request }) => {
        pedidos.push({ corpo: await request.json(), chave: request.headers.get('Idempotency-Key') })
        return json(agendamento(), 201)
      }),
    )
    await abrirLogado()

    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('Qualquer um')

    // Barba coberta; o que se paga é o Corte, a partir do menor preço entre João e Pedro.
    expect(screen.getByText('Qualquer um (definido ao confirmar)')).toBeOnTheScreen()
    expect(screen.getByText('Coberto pela assinatura')).toBeOnTheScreen()
    expect(screen.getByText(/^a partir de R\$\s45,00$/)).toBeOnTheScreen()
    const ultima = consultas.at(-1)
    expect(ultima?.searchParams.get('data')).toBe(hoje)
    expect(ultima?.searchParams.getAll('servicoIds')).toEqual(['20', '21'])
    expect(ultima?.searchParams.get('barbeiroId')).toBeNull()

    await tocar('Confirmar agendamento')

    expect(await screen.findByRole('header', { name: 'Agendamento confirmado' })).toBeOnTheScreen()
    expect(screen.getByText('Pedro')).toBeOnTheScreen()
    expect(screen.getByText(/^R\$\s45,00$/)).toBeOnTheScreen()
    expect(pedidos).toHaveLength(1)
    expect(pedidos[0]?.corpo).toEqual({ unidadeId: 10, servicoIds: [20, 21], inicio: as('14:00') })
    expect(pedidos[0]?.chave).toMatch(/^[0-9a-f-]{36}$/)
  })

  it('com um barbeiro escolhido, mostra o preço dele e envia o barbeiroId', async () => {
    let corpo: unknown = null
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () => json(disponibilidade())),
      http.post(rota('/v1/agendamentos'), async ({ request }) => {
        corpo = await request.json()
        return json(agendamento({ barbeiroId: 1, barbeiroNome: 'João', valorDevido: '80.00' }), 201)
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('João')

    expect(screen.getByText(/^R\$\s80,00$/)).toBeOnTheScreen()
    await tocar('Confirmar agendamento')

    expect(await screen.findByRole('header', { name: 'Agendamento confirmado' })).toBeOnTheScreen()
    expect(corpo).toEqual({
      unidadeId: 10,
      servicoIds: [20, 21],
      barbeiroId: 1,
      inicio: as('14:00'),
    })
  })

  it('horário ocupado na hora de confirmar volta para os horários, e o novo pedido usa outra chave', async () => {
    const chaves: (string | null)[] = []
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () => json(disponibilidade())),
      http.post(rota('/v1/agendamentos'), ({ request }) => {
        chaves.push(request.headers.get('Idempotency-Key'))
        return chaves.length === 1
          ? problema(409, 'HORARIO_INDISPONIVEL')
          : json(agendamento({ inicio: as('14:15'), barbeiroNome: 'João' }), 201)
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('Qualquer um')
    await tocar('Confirmar agendamento')

    expect(
      await screen.findByText('Esse horário acabou de ser ocupado. Escolha outro horário.'),
    ).toBeOnTheScreen()
    expect(screen.getByRole('header', { name: 'Com quem e quando?' })).toBeOnTheScreen()

    await fireEvent.press(screen.getByRole('button', { name: '14:15' }))
    await screen.findByRole('header', { name: 'Confira o agendamento' })
    await tocar('Confirmar agendamento')

    expect(await screen.findByRole('header', { name: 'Agendamento confirmado' })).toBeOnTheScreen()
    expect(chaves).toHaveLength(2)
    expect(chaves[0]).not.toBe(chaves[1])
  })

  it.each([
    {
      codigo: 'AGENDAMENTO_SOBREPOSTO_CONTA',
      status: 409,
      passo: 'Com quem e quando?',
      texto: /Você já tem um agendamento nesse horário\./,
    },
    {
      codigo: 'ANTECEDENCIA_INSUFICIENTE',
      status: 422,
      passo: 'Com quem e quando?',
      texto: /pelo menos 1 hora de antecedência/,
    },
    {
      codigo: 'FORA_DO_HORIZONTE',
      status: 422,
      passo: 'Com quem e quando?',
      texto: /até um mês à frente/,
    },
    {
      codigo: 'BARBEIRO_INDISPONIVEL',
      status: 422,
      passo: 'Com quem e quando?',
      texto: /Escolha outro barbeiro\./,
    },
    {
      codigo: 'SERVICO_INATIVO',
      status: 422,
      passo: 'Quais serviços?',
      texto: /Escolha os serviços de novo\./,
    },
  ])('$codigo na confirmação volta para "$passo"', async ({ codigo, status, passo, texto }) => {
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () => json(disponibilidade())),
      http.post(rota('/v1/agendamentos'), () => problema(status, codigo)),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('João')
    await tocar('Confirmar agendamento')

    expect(await screen.findByRole('header', { name: passo })).toBeOnTheScreen()
    expect(screen.getByText(texto)).toBeOnTheScreen()
  })

  it('mudar os serviços desfaz a escolha do barbeiro e do horário', async () => {
    servidor.use(http.get(rota('/v1/unidades/10/disponibilidade'), () => json(disponibilidade())))
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('João')

    await tocar('Voltar')
    await tocar('Voltar')
    expect(await screen.findByRole('header', { name: 'Quais serviços?' })).toBeOnTheScreen()
    await escolher('checkbox', 'Barba')
    await tocar('Continuar')

    expect(await screen.findByRole('radio', { name: 'Qualquer um' })).toBeChecked()
    expect(screen.getByRole('radio', { name: 'João' })).not.toBeChecked()
    expect(await screen.findByRole('button', { name: '14:00' })).not.toBeSelected()
  })

  it('repetir o mesmo pedido depois de uma falha de rede usa a mesma chave', async () => {
    const chaves: (string | null)[] = []
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () => json(disponibilidade())),
      http.post(rota('/v1/agendamentos'), ({ request }) => {
        chaves.push(request.headers.get('Idempotency-Key'))
        return chaves.length === 1 ? HttpResponse.error() : json(agendamento(), 201)
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('Qualquer um')
    await tocar('Confirmar agendamento')

    expect(await screen.findByText('Não foi possível concluir. Tente de novo.')).toBeOnTheScreen()
    await tocar('Confirmar agendamento')

    expect(await screen.findByRole('header', { name: 'Agendamento confirmado' })).toBeOnTheScreen()
    expect(chaves).toHaveLength(2)
    expect(chaves[0]).toBe(chaves[1])
  })

  it('no limite do plano, explica e não deixa confirmar', async () => {
    let enviou = false
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () =>
        json(
          disponibilidade({
            cobertura: {
              servicos: [
                { servicoId: 20, coberto: true, disponivel: 2 },
                { servicoId: 21, coberto: false },
              ],
              limiteAtingido: true,
            },
          }),
        ),
      ),
      http.post(rota('/v1/agendamentos'), () => {
        enviou = true
        return json(agendamento(), 201)
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('Pedro')

    expect(
      screen.getByText(/Seu plano já tem o máximo de agendamentos futuros\./),
    ).toBeOnTheScreen()
    const botao = screen.getByRole('button', { name: 'Confirmar agendamento' })
    expect(botao).toBeDisabled()
    await fireEvent.press(botao)
    await waitFor(() => expect(enviou).toBe(false))
  })

  it('sem crédito de um serviço coberto, explica e não deixa confirmar', async () => {
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () =>
        json(
          disponibilidade({
            cobertura: {
              servicos: [
                { servicoId: 20, coberto: true, disponivel: 0 },
                { servicoId: 21, coberto: false },
              ],
              limiteAtingido: false,
            },
          }),
        ),
      ),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await irAteOResumo('Pedro')

    expect(screen.getByText(/Os créditos de Corte acabaram neste ciclo\./)).toBeOnTheScreen()
    expect(screen.getByRole('button', { name: 'Confirmar agendamento' })).toBeDisabled()
  })

  it('os barbeiros ficam no carrossel acima do dia, com "Qualquer um" já escolhido', async () => {
    const barbeiroIds: (string | null)[] = []
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), ({ request }) => {
        barbeiroIds.push(new URL(request.url).searchParams.get('barbeiroId'))
        return json(disponibilidade())
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await tocar('Agendar horário')
    await escolher('radio', 'Centro')
    await escolher('checkbox', 'Corte')
    await tocar('Continuar')

    expect(await screen.findByRole('header', { name: 'Com quem e quando?' })).toBeOnTheScreen()
    expect(screen.getByRole('radio', { name: 'Qualquer um' })).toBeChecked()
    expect(screen.getByText('P')).toBeOnTheScreen()
    await screen.findByRole('button', { name: '14:00' })

    await escolher('radio', 'Pedro')
    expect(screen.getByRole('radio', { name: 'Pedro' })).toBeChecked()
    await waitFor(() => expect(barbeiroIds).toContain('2'))
    expect(barbeiroIds[0]).toBeNull()
  })

  it('se o dia vira com a tela aberta, os dias passam a começar no novo hoje', async () => {
    const datas: (string | null)[] = []
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), ({ request }) => {
        datas.push(new URL(request.url).searchParams.get('data'))
        return json(disponibilidade())
      }),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await tocar('Agendar horário')
    await escolher('radio', 'Centro')
    await escolher('checkbox', 'Corte')
    await tocar('Continuar')
    await fireEvent.press(await screen.findByRole('button', { name: '14:00' }))
    await screen.findByRole('header', { name: 'Confira o agendamento' })
    await tocar('Voltar')
    expect(screen.getByRole('button', { name: '14:00' })).toBeSelected()

    const amanha = somarDias(hoje, 1)
    await act(async () => {
      jest.setSystemTime(Date.now() + 24 * 60 * 60 * 1000)
      jest.advanceTimersByTime(INTERVALO_DA_CONFERENCIA_MS)
    })

    expect(
      await screen.findByRole('button', { name: formatarDiaCurto(amanha), selected: true }),
    ).toBeOnTheScreen()
    expect(screen.queryByRole('button', { name: formatarDiaCurto(hoje) })).toBeNull()
    await waitFor(() => expect(datas).toContain(amanha))
    expect(await screen.findByRole('button', { name: '14:00' })).not.toBeSelected()
  })

  it('sem horário livre no dia, avisa', async () => {
    servidor.use(
      http.get(rota('/v1/unidades/10/disponibilidade'), () =>
        json(disponibilidade({ horarios: [] })),
      ),
    )
    await abrirLogado()
    await screen.findByText('Olá, Carlos Lima')
    await tocar('Agendar horário')
    await escolher('radio', 'Centro')
    await escolher('checkbox', 'Corte')
    await tocar('Continuar')
    await escolher('radio', 'Qualquer um')

    expect(
      await screen.findByText('Nenhum horário livre neste dia. Tente outro dia.'),
    ).toBeOnTheScreen()
  })
})
