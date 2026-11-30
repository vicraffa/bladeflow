import { screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderizarApp } from '@/testes/renderizar'
import { exemplos, json, problema, servidor, sessaoCom } from '@/testes/servidor'

describe('login', () => {
  it('entra com canal PAINEL e vai para a agenda', async () => {
    let corpo: unknown = null
    let logado = false
    servidor.use(
      http.post('/v1/auth/login', async ({ request }) => {
        corpo = await request.json()
        logado = true
        return new HttpResponse(null, { status: 204 })
      }),
      http.get('/v1/me', () => (logado ? json(exemplos.admin) : problema(401, 'NAO_AUTENTICADO'))),
      http.get('/v1/unidades', () => json([])),
    )
    const { usuario, roteador } = renderizarApp('/login')

    await usuario.type(screen.getByLabelText('Telefone'), '(11) 99999-0000')
    await usuario.type(screen.getByLabelText('Senha'), 'senha-segura')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    await waitFor(() => expect(roteador.state.location.pathname).toBe('/agenda'))
    expect(corpo).toEqual({ telefone: '(11) 99999-0000', senha: 'senha-segura', canal: 'PAINEL' })
    expect(await screen.findByRole('heading', { name: 'Agenda' })).toBeInTheDocument()
  })

  it('mostra a mensagem de CREDENCIAIS_INVALIDAS e continua no login', async () => {
    servidor.use(http.post('/v1/auth/login', () => problema(401, 'CREDENCIAIS_INVALIDAS')))
    const { usuario, roteador } = renderizarApp('/login')

    await usuario.type(screen.getByLabelText('Telefone'), '11999990000')
    await usuario.type(screen.getByLabelText('Senha'), 'errada')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByText('Telefone ou senha incorretos.')).toBeInTheDocument()
    expect(roteador.state.location.pathname).toBe('/login')
  })

  it('valida os campos antes de chamar a API', async () => {
    const { usuario } = renderizarApp('/login')
    await usuario.click(screen.getByRole('button', { name: 'Entrar' }))
    expect(await screen.findByText('Informe o telefone com DDD.')).toBeInTheDocument()
    expect(screen.getByText('Informe a senha.')).toBeInTheDocument()
  })

  it('sem sessão, a área do painel volta para o login', async () => {
    servidor.use(
      http.get('/v1/me', () => problema(401, 'NAO_AUTENTICADO')),
      http.get('/v1/unidades', () => problema(401, 'NAO_AUTENTICADO')),
      http.post('/v1/auth/renovacao', () => problema(401, 'SESSAO_INVALIDA')),
    )
    const { roteador } = renderizarApp('/cadastros/unidades')
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/login'))
    expect(await screen.findByRole('heading', { name: 'Entrar no painel' })).toBeInTheDocument()
  })
})

describe('recuperação de senha', () => {
  it('pede o código e redefine com canal PAINEL', async () => {
    const corpos: unknown[] = []
    let logado = false
    servidor.use(
      http.post('/v1/auth/recuperacao', async ({ request }) => {
        corpos.push(await request.json())
        return json({ mensagem: 'ok' }, 202)
      }),
      http.post('/v1/auth/recuperacao/confirmacao', async ({ request }) => {
        corpos.push(await request.json())
        logado = true
        return new HttpResponse(null, { status: 204 })
      }),
      http.get('/v1/me', () =>
        logado ? json(exemplos.barbeiro) : problema(401, 'NAO_AUTENTICADO'),
      ),
      http.get('/v1/unidades', () => json([])),
    )
    const { usuario, roteador } = renderizarApp('/recuperar-senha')

    await usuario.type(screen.getByLabelText('Telefone'), '11999990001')
    await usuario.click(screen.getByRole('button', { name: 'Enviar código' }))
    await usuario.type(await screen.findByLabelText('Código'), '123456')
    await usuario.type(screen.getByLabelText('Nova senha'), 'nova-senha-1')
    await usuario.type(screen.getByLabelText('Repita a nova senha'), 'nova-senha-1')
    await usuario.click(screen.getByRole('button', { name: 'Salvar e entrar' }))

    await waitFor(() => expect(roteador.state.location.pathname).toBe('/minha-agenda'))
    expect(corpos).toEqual([
      { telefone: '11999990001' },
      { telefone: '11999990001', codigo: '123456', novaSenha: 'nova-senha-1', canal: 'PAINEL' },
    ])
  })

  it('mostra CODIGO_INVALIDO', async () => {
    servidor.use(
      http.post('/v1/auth/recuperacao', () => json({ mensagem: 'ok' }, 202)),
      http.post('/v1/auth/recuperacao/confirmacao', () => problema(422, 'CODIGO_INVALIDO')),
    )
    const { usuario } = renderizarApp('/recuperar-senha')
    await usuario.type(screen.getByLabelText('Telefone'), '11999990001')
    await usuario.click(screen.getByRole('button', { name: 'Enviar código' }))
    await usuario.type(await screen.findByLabelText('Código'), '000000')
    await usuario.type(screen.getByLabelText('Nova senha'), 'nova-senha-1')
    await usuario.type(screen.getByLabelText('Repita a nova senha'), 'nova-senha-1')
    await usuario.click(screen.getByRole('button', { name: 'Salvar e entrar' }))
    expect(await screen.findByText(/Código inválido ou vencido/)).toBeInTheDocument()
  })
})

describe('menu por perfil', () => {
  function itensDoMenu() {
    const menu = screen.getAllByRole('navigation', { name: 'Menu' })[0]
    if (!menu) throw new Error('menu ausente')
    return within(menu)
      .getAllByRole('link')
      .map((l) => l.textContent?.trim())
  }

  it('ADMIN vê a recepção e a Gestão', async () => {
    sessaoCom(exemplos.admin)
    renderizarApp('/agenda')
    await screen.findByRole('heading', { name: 'Agenda' })
    expect(itensDoMenu()).toEqual([
      'Agenda',
      'Pendências',
      'Clientes',
      'Assinaturas',
      'Relatórios',
      'Planos',
      'Cadastros',
      'Equipe',
    ])
    expect(screen.getByText('Admin · Atendente')).toBeInTheDocument()
  })

  it('ATENDENTE não vê a Gestão nem entra nos Cadastros', async () => {
    sessaoCom(exemplos.atendente)
    const { roteador } = renderizarApp('/cadastros/unidades')
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/agenda'))
    expect(itensDoMenu()).toEqual(['Agenda', 'Pendências', 'Clientes', 'Assinaturas', 'Relatórios'])
    expect(screen.queryByText('Gestão')).not.toBeInTheDocument()
  })

  it('só BARBEIRO começa na minha agenda e vê só o que é dele', async () => {
    sessaoCom(exemplos.barbeiro)
    const { roteador } = renderizarApp('/')
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/minha-agenda'))
    expect(itensDoMenu()).toEqual(['Minha agenda', 'Meu faturamento'])
  })

  it('quem tem vários perfis vê a união dos menus', async () => {
    sessaoCom({ id: 9, nome: 'Dono', perfis: ['ADMIN', 'BARBEIRO'] })
    renderizarApp('/agenda')
    await screen.findByRole('heading', { name: 'Agenda' })
    expect(itensDoMenu()).toContain('Minha agenda')
    expect(itensDoMenu()).toContain('Cadastros')
  })

  it('sair chama o logout e volta ao login', async () => {
    sessaoCom(exemplos.admin)
    let saiu = false
    servidor.use(
      http.post('/v1/auth/logout', () => {
        saiu = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { usuario, roteador } = renderizarApp('/agenda')
    await screen.findByRole('heading', { name: 'Agenda' })
    await usuario.click(screen.getAllByRole('button', { name: 'Sair' })[0]!)
    await waitFor(() => expect(roteador.state.location.pathname).toBe('/login'))
    expect(saiu).toBe(true)
  })
})

describe('seletor de unidade', () => {
  it('vai na URL e fica lembrado no aparelho (só o id)', async () => {
    sessaoCom(exemplos.admin)
    const { usuario, roteador } = renderizarApp('/agenda')
    await screen.findByRole('option', { name: 'Norte' })
    await usuario.selectOptions(screen.getByLabelText('Unidade'), '11')
    expect(roteador.state.location.search).toBe('?unidade=11')
    expect(localStorage.getItem('bladeflow.unidade')).toBe('11')
  })

  it('volta para a URL ao abrir sem ela', async () => {
    localStorage.setItem('bladeflow.unidade', '10')
    sessaoCom(exemplos.admin)
    const { roteador } = renderizarApp('/agenda')
    await waitFor(() => expect(roteador.state.location.search).toBe('?unidade=10'))
  })
})
