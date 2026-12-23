import type { Esquemas } from '@bladeflow/api-client'
import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderizarApp } from '@/testes/renderizar'
import { exemplos, json, problema, servidor, sessaoCom } from '@/testes/servidor'
import type { ConfirmacaoDaAgendaFutura } from './viewmodels/agendaFutura'
import { DialogoDaPrevia } from './views/DialogoDaPrevia'

function painel() {
  return within(screen.getByRole('dialog'))
}

describe('Cadastros · Unidades', () => {
  it('lista as unidades com o resumo do funcionamento', async () => {
    sessaoCom(exemplos.admin)
    renderizarApp('/cadastros/unidades')
    const tabela = await screen.findByRole('table')
    expect(within(tabela).getByText('Centro')).toBeInTheDocument()
    expect(within(tabela).getByText('Seg a Ter 09:00–19:00')).toBeInTheDocument()
    expect(within(tabela).getByText('Norte')).toBeInTheDocument()
  })

  it('cria a unidade e grava a semana de funcionamento', async () => {
    sessaoCom(exemplos.admin)
    let criada: unknown = null
    let semana: unknown = null
    servidor.use(
      http.post('/v1/unidades', async ({ request }) => {
        criada = await request.json()
        return json<Esquemas['UnidadeResposta']>(
          { ...exemplos.unidadeNorte, id: 12, nome: 'Sul' },
          201,
        )
      }),
      http.put('/v1/unidades/:id/funcionamento', async ({ request, params }) => {
        semana = { id: params.id, corpo: await request.json() }
        return json([{ diaSemana: 1, inicio: '09:00', fim: '18:00' }])
      }),
      http.get('/v1/unidades/:id/excecoes', () => json([])),
    )
    const { usuario } = renderizarApp('/cadastros/unidades')
    await usuario.click(await screen.findByRole('button', { name: 'Nova unidade' }))

    await usuario.type(painel().getByLabelText('Nome'), 'Sul')
    await usuario.type(painel().getByLabelText('Endereço'), 'Rua C, 300')
    await usuario.type(painel().getByLabelText('Telefone'), '(11) 98888-7777')
    await usuario.click(painel().getByRole('button', { name: 'Adicionar intervalo: Segunda' }))
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))

    await waitFor(() => expect(semana).not.toBeNull())
    expect(criada).toEqual({
      nome: 'Sul',
      endereco: 'Rua C, 300',
      telefone: '(11) 98888-7777',
      antecedenciaCancelamentoHoras: 24,
    })
    expect(semana).toEqual({ id: '12', corpo: [{ diaSemana: 1, inicio: '09:00', fim: '18:00' }] })
    expect(await screen.findByText('Unidade salva')).toBeInTheDocument()
  })

  it('mostra no campo o erro de validação da API', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(
      http.post('/v1/unidades', () =>
        problema(400, 'VALIDACAO', {
          erros: [{ campo: 'telefone', mensagem: 'Informe um telefone do Brasil com DDD.' }],
        }),
      ),
    )
    const { usuario } = renderizarApp('/cadastros/unidades')
    await usuario.click(await screen.findByRole('button', { name: 'Nova unidade' }))
    await usuario.type(painel().getByLabelText('Nome'), 'Sul')
    await usuario.type(painel().getByLabelText('Endereço'), 'Rua C')
    await usuario.type(painel().getByLabelText('Telefone'), '1100000000')
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    expect(await painel().findByText('Informe um telefone do Brasil com DDD.')).toBeInTheDocument()
    expect(painel().getByLabelText('Telefone')).toHaveAttribute('aria-invalid', 'true')
  })

  it('recusa intervalos sobrepostos antes de chamar a API', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/unidades/:id/excecoes', () => json([])))
    const { usuario } = renderizarApp('/cadastros/unidades')
    await usuario.click((await screen.findAllByRole('button', { name: 'Editar Centro' }))[0]!)
    await usuario.click(painel().getByRole('button', { name: 'Adicionar intervalo: Segunda' }))
    fireEvent.change(painel().getByLabelText('Segunda, Início 2'), { target: { value: '12:00' } })
    fireEvent.change(painel().getByLabelText('Segunda, Fim 2'), { target: { value: '20:00' } })
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    expect(await painel().findByText('Há intervalos sobrepostos no mesmo dia.')).toBeInTheDocument()
  })

  it('a edição carrega a semana do detalhe da unidade, não do item da lista', async () => {
    // Regressão: a lista da API devolve `funcionamento` vazio; salvar a partir dela apagaria a semana.
    sessaoCom(exemplos.admin)
    let semanaEnviada: unknown = null
    servidor.use(
      http.get('/v1/unidades', () => json([{ ...exemplos.unidadeCentro, funcionamento: [] }])),
      http.get('/v1/unidades/:id/excecoes', () => json([])),
      http.put('/v1/unidades/:id', () => json(exemplos.unidadeCentro)),
      http.put('/v1/unidades/:id/funcionamento', async ({ request }) => {
        semanaEnviada = await request.json()
        return json(exemplos.unidadeCentro.funcionamento)
      }),
    )
    const { usuario } = renderizarApp('/cadastros/unidades')
    await usuario.click((await screen.findAllByRole('button', { name: 'Editar Centro' }))[0]!)
    await waitFor(() => expect(painel().getByLabelText('Segunda, Início 1')).toHaveValue('09:00'))
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    await waitFor(() => expect(semanaEnviada).toEqual(exemplos.unidadeCentro.funcionamento))
  })

  it('UNIDADE_COM_BARBEIROS ao inativar vira toast com a explicação', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(
      http.get('/v1/unidades/:id/excecoes', () => json([])),
      http.post('/v1/unidades/:id/inativacao', () => problema(409, 'UNIDADE_COM_BARBEIROS')),
    )
    const { usuario } = renderizarApp('/cadastros/unidades')
    await usuario.click((await screen.findAllByRole('button', { name: 'Editar Centro' }))[0]!)
    await usuario.click(painel().getByRole('button', { name: 'Inativar unidade' }))
    expect(await screen.findByText('A unidade tem barbeiros ativos.')).toBeInTheDocument()
  })
})

describe('Cadastros · Serviços', () => {
  function comServicos() {
    servidor.use(http.get('/v1/servicos', () => json([exemplos.corte, exemplos.barba])))
  }

  it('lista com duração e preço em reais', async () => {
    sessaoCom(exemplos.admin)
    comServicos()
    renderizarApp('/cadastros/servicos')
    const tabela = await screen.findByRole('table')
    expect(within(tabela).getByText('Corte')).toBeInTheDocument()
    expect(within(tabela).getByText('30 min')).toBeInTheDocument()
    expect(within(tabela).getByText('R$ 45,00')).toBeInTheDocument()
  })

  it('cria com o preço no formato da API', async () => {
    sessaoCom(exemplos.admin)
    comServicos()
    let corpo: unknown = null
    servidor.use(
      http.post('/v1/servicos', async ({ request }) => {
        corpo = await request.json()
        return json({ ...exemplos.corte, id: 22, nome: 'Sobrancelha' }, 201)
      }),
    )
    const { usuario } = renderizarApp('/cadastros/servicos')
    await usuario.click(await screen.findByRole('button', { name: 'Novo serviço' }))
    await usuario.type(painel().getByLabelText('Nome'), 'Sobrancelha')
    await usuario.selectOptions(painel().getByLabelText('Duração'), '15')
    await usuario.type(painel().getByLabelText('Preço de referência (R$)'), '20,5')
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    await waitFor(() =>
      expect(corpo).toEqual({ nome: 'Sobrancelha', duracaoMinutos: 15, precoReferencia: '20.50' }),
    )
  })

  it('preço com mais de 2 casas é recusado no campo', async () => {
    sessaoCom(exemplos.admin)
    comServicos()
    const { usuario } = renderizarApp('/cadastros/servicos')
    await usuario.click(await screen.findByRole('button', { name: 'Novo serviço' }))
    await usuario.type(painel().getByLabelText('Nome'), 'X')
    await usuario.type(painel().getByLabelText('Preço de referência (R$)'), '10,999')
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    expect(
      await painel().findByText('Informe um valor com até 2 casas, ex.: 45,00.'),
    ).toBeInTheDocument()
  })

  it('erro de validação da API aparece no campo', async () => {
    sessaoCom(exemplos.admin)
    comServicos()
    servidor.use(
      http.post('/v1/servicos', () =>
        problema(400, 'VALIDACAO', {
          erros: [{ campo: 'nome', mensagem: 'Preencha este campo (até 80 caracteres).' }],
        }),
      ),
    )
    const { usuario } = renderizarApp('/cadastros/servicos')
    await usuario.click(await screen.findByRole('button', { name: 'Novo serviço' }))
    await usuario.type(painel().getByLabelText('Nome'), 'Corte')
    await usuario.type(painel().getByLabelText('Preço de referência (R$)'), '10')
    await usuario.click(painel().getByRole('button', { name: 'Salvar' }))
    expect(
      await painel().findByText('Preencha este campo (até 80 caracteres).'),
    ).toBeInTheDocument()
  })
})

describe('Cadastros · Barbeiros', () => {
  const joao: Esquemas['BarbeiroResposta'] = {
    id: 30,
    nome: 'João Lima',
    unidadeId: 10,
    ativo: true,
    servicos: [{ servicoId: 20, nome: 'Corte', duracaoMinutos: 30, preco: '50.00' }],
  }

  it('lista filtrando pela unidade da URL', async () => {
    sessaoCom(exemplos.admin)
    let consulta = ''
    servidor.use(
      http.get('/v1/barbeiros', ({ request }) => {
        consulta = new URL(request.url).search
        return json([joao])
      }),
    )
    renderizarApp('/equipe/barbeiros?unidade=10')
    const tabela = await screen.findByRole('table')
    expect(within(tabela).getByText('João Lima')).toBeInTheDocument()
    expect(within(tabela).getByText('Corte')).toBeInTheDocument()
    expect(consulta).toContain('unidadeId=10')
  })

  it('telefone de conta existente mostra o aviso depois de criar', async () => {
    sessaoCom(exemplos.admin)
    let corpo: unknown = null
    servidor.use(
      http.get('/v1/barbeiros', () => json([])),
      http.post('/v1/barbeiros', async ({ request }) => {
        corpo = await request.json()
        return json<Esquemas['BarbeiroCriado']>({ id: 31, usuarioId: 1, contaExistente: true }, 201)
      }),
    )
    const { usuario } = renderizarApp('/equipe/barbeiros?unidade=10')
    await usuario.click(await screen.findByRole('button', { name: 'Novo barbeiro' }))
    await usuario.type(painel().getByLabelText('Nome'), 'Ana Paula')
    await usuario.type(painel().getByLabelText('Telefone'), '11999990000')
    await usuario.click(painel().getByRole('button', { name: 'Cadastrar barbeiro' }))
    expect(await painel().findByText('Este telefone já tinha conta')).toBeInTheDocument()
    expect(corpo).toEqual({ nome: 'Ana Paula', telefone: '11999990000', unidadeId: 10 })
    expect(painel().getByRole('link', { name: 'Abrir cadastro do barbeiro' })).toHaveAttribute(
      'href',
      '/equipe/barbeiros/31?unidade=10',
    )
  })

  it('conta nova explica o primeiro acesso', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(
      http.get('/v1/barbeiros', () => json([])),
      http.post('/v1/barbeiros', () => json({ id: 32, usuarioId: 5, contaExistente: false }, 201)),
    )
    const { usuario } = renderizarApp('/equipe/barbeiros?unidade=10')
    await usuario.click(await screen.findByRole('button', { name: 'Novo barbeiro' }))
    await usuario.type(painel().getByLabelText('Nome'), 'Novo')
    await usuario.type(painel().getByLabelText('Telefone'), '11999990002')
    await usuario.click(painel().getByRole('button', { name: 'Cadastrar barbeiro' }))
    expect(await painel().findByText('Conta criada sem senha')).toBeInTheDocument()
  })

  it('JA_E_BARBEIRO vira toast', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(
      http.get('/v1/barbeiros', () => json([])),
      http.post('/v1/barbeiros', () => problema(409, 'JA_E_BARBEIRO')),
    )
    const { usuario } = renderizarApp('/equipe/barbeiros?unidade=10')
    await usuario.click(await screen.findByRole('button', { name: 'Novo barbeiro' }))
    await usuario.type(painel().getByLabelText('Nome'), 'João')
    await usuario.type(painel().getByLabelText('Telefone'), '11999990003')
    await usuario.click(painel().getByRole('button', { name: 'Cadastrar barbeiro' }))
    expect(
      await screen.findByText('Este telefone já é de um barbeiro cadastrado.'),
    ).toBeInTheDocument()
  })

  it('no detalhe, grava serviços com preço e a jornada', async () => {
    sessaoCom(exemplos.admin)
    const enviados: Record<string, unknown> = {}
    servidor.use(
      http.get('/v1/servicos', () => json([exemplos.corte, exemplos.barba])),
      http.get('/v1/barbeiros/:id', () =>
        json<Esquemas['BarbeiroDetalheResposta']>({
          barbeiro: joao,
          jornada: [{ diaSemana: 1, inicio: '09:00', fim: '18:00' }],
          bloqueiosFuturos: [],
        }),
      ),
      http.put('/v1/barbeiros/:id/servicos', async ({ request }) => {
        enviados.servicos = await request.json()
        return json(joao)
      }),
      http.post('/v1/barbeiros/:id/jornada/previa', () => json([])),
      http.put('/v1/barbeiros/:id/jornada', async ({ request }) => {
        enviados.jornada = await request.json()
        return json([])
      }),
    )
    const { usuario } = renderizarApp('/equipe/barbeiros/30')
    expect(await screen.findByRole('heading', { name: 'João Lima' })).toBeInTheDocument()

    await usuario.click(screen.getByRole('checkbox', { name: 'Barba · 15 min' }))
    const precoBarba = screen.getByLabelText('Preço de Barba (R$)')
    await usuario.clear(precoBarba)
    await usuario.type(precoBarba, '30')
    await usuario.click(screen.getByRole('button', { name: 'Salvar serviços' }))
    await waitFor(() =>
      expect(enviados.servicos).toEqual([
        { servicoId: 20, preco: '50.00' },
        { servicoId: 21, preco: '30.00' },
      ]),
    )

    await usuario.click(screen.getByRole('button', { name: 'Adicionar intervalo: Sábado' }))
    await usuario.click(screen.getByRole('button', { name: 'Salvar jornada' }))
    await waitFor(() =>
      expect(enviados.jornada).toEqual([
        { diaSemana: 1, inicio: '09:00', fim: '18:00' },
        { diaSemana: 6, inicio: '09:00', fim: '18:00' },
      ]),
    )
  })

  it('cria bloqueio com o horário de São Paulo', async () => {
    sessaoCom(exemplos.admin)
    let corpo: unknown = null
    servidor.use(
      http.get('/v1/servicos', () => json([])),
      http.get('/v1/barbeiros/:id', () =>
        json({ barbeiro: joao, jornada: [], bloqueiosFuturos: [] }),
      ),
      http.get('/v1/barbeiros/:id/bloqueios/previa', () => json([])),
      http.post('/v1/barbeiros/:id/bloqueios', async ({ request }) => {
        corpo = await request.json()
        return json({ id: 1 }, 201)
      }),
    )
    const { usuario } = renderizarApp('/equipe/barbeiros/30')
    await screen.findByRole('heading', { name: 'João Lima' })
    fireEvent.change(screen.getByLabelText('Data de início'), { target: { value: '2026-12-04' } })
    fireEvent.change(screen.getByLabelText('Hora de início'), { target: { value: '15:00' } })
    fireEvent.change(screen.getByLabelText('Data de fim'), { target: { value: '2026-12-04' } })
    fireEvent.change(screen.getByLabelText('Hora de fim'), { target: { value: '16:00' } })
    await usuario.type(screen.getByLabelText('Motivo'), 'Consulta')
    await usuario.click(screen.getByRole('button', { name: 'Adicionar bloqueio' }))
    await waitFor(() =>
      expect(corpo).toEqual({
        inicio: '2026-12-04T15:00:00.000-03:00',
        fim: '2026-12-04T16:00:00.000-03:00',
        motivo: 'Consulta',
      }),
    )
  })
})

describe('Cadastros · Barbeiros · prévia da agenda futura', () => {
  it('o diálogo da prévia mostra os afetados e o botão de confirmar', () => {
    const vm: ConfirmacaoDaAgendaFutura = {
      aberto: true,
      titulo: 'Realocar para Norte?',
      rotuloConfirmar: 'Confirmar e realocar',
      quantos: '1 agendamento futuro será afetado.',
      itens: [
        { id: 7, quando: '23/12/2026 10:00–10:30', cliente: 'Maria Souza', servicos: 'Corte' },
      ],
      mudou: false,
      ocupado: false,
      iniciar: async () => undefined,
      confirmar: async () => undefined,
      fechar: () => undefined,
    }
    render(<DialogoDaPrevia vm={vm} />)
    expect(screen.getByText(/Maria Souza/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Confirmar e realocar' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Voltar' })).toBeInTheDocument()
  })
})

describe('Equipe · abas e Barbeiros (Tarefa G)', () => {
  const joao: Esquemas['BarbeiroResposta'] = {
    id: 30,
    nome: 'João Lima',
    unidadeId: 10,
    ativo: true,
    servicos: [],
  }

  it('/cadastros/barbeiros redireciona para a Equipe, mantendo a unidade', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/barbeiros', () => json([])))
    const { roteador } = renderizarApp('/cadastros/barbeiros?unidade=10')
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/equipe/barbeiros'))
    expect(roteador.state.location.search).toBe('?unidade=10')
  })

  it('/cadastros/barbeiros/:id redireciona para o barbeiro na Equipe', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/barbeiros/:id', () => json(joao)))
    const { roteador } = renderizarApp('/cadastros/barbeiros/30?unidade=10')
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/equipe/barbeiros/30'))
    expect(roteador.state.location.search).toBe('?unidade=10')
  })

  it('a Equipe mostra as abas Usuários (ativa) e Barbeiros', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/usuarios', () => json([])))
    renderizarApp('/equipe')
    const abas = within(await screen.findByRole('navigation', { name: 'Equipe' }))
    expect(abas.getByRole('link', { name: 'Usuários' })).toHaveAttribute('aria-current', 'page')
    expect(abas.getByRole('link', { name: 'Barbeiros' })).not.toHaveAttribute('aria-current')
  })

  it('Barbeiros da Equipe marca a própria aba e mantém a unidade nas outras', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(http.get('/v1/barbeiros', () => json([joao])))
    renderizarApp('/equipe/barbeiros?unidade=10')
    const abas = within(await screen.findByRole('navigation', { name: 'Equipe' }))
    expect(abas.getByRole('link', { name: 'Barbeiros' })).toHaveAttribute('aria-current', 'page')
    expect(abas.getByRole('link', { name: 'Usuários' })).not.toHaveAttribute('aria-current')
    expect(abas.getByRole('link', { name: 'Usuários' })).toHaveAttribute(
      'href',
      '/equipe?unidade=10',
    )
  })

  it('Cadastros tem só Unidades e Serviços', async () => {
    sessaoCom(exemplos.admin)
    servidor.use(
      http.get('/v1/unidades', () => json([exemplos.unidadeCentro])),
      http.get('/v1/unidades/:id/excecoes', () => json([])),
    )
    renderizarApp('/cadastros/unidades')
    const abas = within(await screen.findByRole('navigation', { name: 'Cadastros' }))
    expect(abas.getAllByRole('link').map((a) => a.textContent)).toEqual(['Unidades', 'Serviços'])
  })
})
