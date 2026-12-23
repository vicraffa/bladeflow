import { http, HttpResponse } from 'msw'
import { fireEvent, renderRouter, screen, waitFor } from 'expo-router/testing-library'
import { estadoDaSessao, iniciarSessao, tokenDeAcesso } from '@/lib/sessao'
import { exemplos, json, problema, rota, servidor, sessao } from '@/testes/servidor'

/**
 * Abre o app numa rota. O `renderRouter` liga os timers falsos do Jest; as buscas (`findBy*`,
 * `waitFor`) avançam esses timers enquanto esperam a resposta da API.
 */
function abrir(url: string) {
  return renderRouter('app', { initialUrl: url })
}

async function digitar(rotulo: string, texto: string) {
  await fireEvent.changeText(screen.getByLabelText(rotulo), texto)
}

async function tocar(nome: string) {
  await fireEvent.press(screen.getByRole('button', { name: nome }))
}

/** API de uma conta já logada: o /v1/me só responde com o token de acesso esperado. */
function contaLogada(token = 'acesso-1') {
  servidor.use(
    http.get(rota('/v1/me'), ({ request }) =>
      request.headers.get('Authorization') === `Bearer ${token}`
        ? json(exemplos.cliente)
        : problema(401, 'NAO_AUTENTICADO'),
    ),
    http.get(rota('/v1/me/agendamentos'), () => json(exemplos.semAgendamentos)),
  )
}

describe('entrar', () => {
  it('entra com canal APP, guarda a sessão e mostra a área do cliente', async () => {
    let corpo: unknown = null
    servidor.use(
      http.post(rota('/v1/auth/login'), async ({ request }) => {
        corpo = await request.json()
        return json(sessao(1))
      }),
    )
    contaLogada()
    await abrir('/')

    expect(await screen.findByRole('header', { name: 'Entrar' })).toBeOnTheScreen()
    await digitar('Telefone', '(11) 98765-4321')
    await digitar('Senha', 'senha-segura')
    await tocar('Entrar')

    expect(await screen.findByText('Olá, Carlos Lima')).toBeOnTheScreen()
    expect(corpo).toEqual({ telefone: '(11) 98765-4321', senha: 'senha-segura', canal: 'APP' })
    expect(tokenDeAcesso()).toBe('acesso-1')
  })

  it('mostra a mensagem de CREDENCIAIS_INVALIDAS e continua no login', async () => {
    servidor.use(http.post(rota('/v1/auth/login'), () => problema(401, 'CREDENCIAIS_INVALIDAS')))
    await abrir('/')

    await digitar('Telefone', '11987654321')
    await digitar('Senha', 'errada')
    await tocar('Entrar')

    expect(await screen.findByText('Telefone ou senha incorretos.')).toBeOnTheScreen()
    expect(estadoDaSessao()).toBe('anonimo')
  })

  it('valida os campos antes de chamar a API', async () => {
    await abrir('/')
    await tocar('Entrar')
    expect(await screen.findByText('Informe o telefone com DDD.')).toBeOnTheScreen()
    expect(screen.getByText('Informe a senha.')).toBeOnTheScreen()
  })

  it('com sessão guardada, abre direto na área do cliente', async () => {
    contaLogada()
    await iniciarSessao(sessao(1))
    await abrir('/')
    expect(await screen.findByText('Olá, Carlos Lima')).toBeOnTheScreen()
  })
})

describe('criar conta', () => {
  it('envia os dados com a versão dos termos, confirma o código e entra', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.get(rota('/v1/config/termos'), () => json(exemplos.termos)),
      http.post(rota('/v1/auth/cadastro'), async ({ request }) => {
        corpos.push(await request.json())
        return json({ mensagem: 'ok' }, 202)
      }),
      http.post(rota('/v1/auth/cadastro/confirmacao'), async ({ request }) => {
        corpos.push(await request.json())
        return json(sessao(1))
      }),
    )
    contaLogada()
    await abrir('/cadastro')

    await digitar('Nome', 'Carlos Lima')
    await digitar('Telefone', '(11) 98765-4321')
    await digitar('Senha', 'senha-segura')
    await digitar('Repita a senha', 'senha-segura')
    await fireEvent.press(
      await screen.findByRole('checkbox', {
        name: 'Li e aceito os termos de uso e a política de privacidade (versão 2026-12).',
      }),
    )
    await tocar('Continuar')

    expect(await screen.findByRole('header', { name: 'Digite o código' })).toBeOnTheScreen()
    await digitar('Código', '123456')
    await tocar('Confirmar e entrar')

    expect(await screen.findByText('Olá, Carlos Lima')).toBeOnTheScreen()
    expect(corpos).toEqual([
      {
        nome: 'Carlos Lima',
        telefone: '(11) 98765-4321',
        senha: 'senha-segura',
        versaoTermos: '2026-12',
      },
      { telefone: '(11) 98765-4321', codigo: '123456' },
    ])
  })

  it('não envia sem o aceite dos termos e com as senhas diferentes', async () => {
    let enviou = false
    servidor.use(
      http.get(rota('/v1/config/termos'), () => json(exemplos.termos)),
      http.post(rota('/v1/auth/cadastro'), () => {
        enviou = true
        return json({ mensagem: 'ok' }, 202)
      }),
    )
    await abrir('/cadastro')

    await screen.findByRole('checkbox')
    await digitar('Nome', 'Carlos Lima')
    await digitar('Telefone', '11987654321')
    await digitar('Senha', 'senha-segura')
    await digitar('Repita a senha', 'outra-senha')
    await tocar('Continuar')

    expect(await screen.findByText('Para criar a conta, aceite os termos.')).toBeOnTheScreen()
    expect(screen.getByText('As senhas não são iguais.')).toBeOnTheScreen()
    expect(enviou).toBe(false)
  })

  it('com TERMOS_DESATUALIZADOS, carrega a versão nova e pede o aceite de novo', async () => {
    let versao = '2026-12'
    servidor.use(
      http.get(rota('/v1/config/termos'), () => json({ versao })),
      http.post(rota('/v1/auth/cadastro'), () => {
        versao = '2027-01'
        return problema(422, 'TERMOS_DESATUALIZADOS')
      }),
    )
    await abrir('/cadastro')

    await digitar('Nome', 'Carlos Lima')
    await digitar('Telefone', '11987654321')
    await digitar('Senha', 'senha-segura')
    await digitar('Repita a senha', 'senha-segura')
    await fireEvent.press(await screen.findByRole('checkbox'))
    await tocar('Continuar')

    expect(await screen.findByText(/Os termos foram atualizados\./)).toBeOnTheScreen()
    const caixa = await screen.findByRole('checkbox', {
      name: 'Li e aceito os termos de uso e a política de privacidade (versão 2027-01).',
    })
    expect(caixa).not.toBeChecked()
  })

  it('código errado mostra CODIGO_INVALIDO e continua no passo do código', async () => {
    servidor.use(
      http.get(rota('/v1/config/termos'), () => json(exemplos.termos)),
      http.post(rota('/v1/auth/cadastro'), () => json({ mensagem: 'ok' }, 202)),
      http.post(rota('/v1/auth/cadastro/confirmacao'), () => problema(422, 'CODIGO_INVALIDO')),
    )
    await abrir('/cadastro')

    await digitar('Nome', 'Carlos Lima')
    await digitar('Telefone', '11987654321')
    await digitar('Senha', 'senha-segura')
    await digitar('Repita a senha', 'senha-segura')
    await fireEvent.press(await screen.findByRole('checkbox'))
    await tocar('Continuar')
    await screen.findByRole('header', { name: 'Digite o código' })
    await digitar('Código', '000000')
    await tocar('Confirmar e entrar')

    expect(
      await screen.findByText('Código inválido ou vencido. Peça um novo código.'),
    ).toBeOnTheScreen()
    expect(estadoDaSessao()).toBe('anonimo')
  })
})

describe('recuperar senha', () => {
  it('pede o código, define a senha nova com canal APP e entra', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.post(rota('/v1/auth/recuperacao'), async ({ request }) => {
        corpos.push(await request.json())
        return json({ mensagem: 'ok' }, 202)
      }),
      http.post(rota('/v1/auth/recuperacao/confirmacao'), async ({ request }) => {
        corpos.push(await request.json())
        return json(sessao(1))
      }),
    )
    contaLogada()
    await abrir('/')

    await tocar('Esqueci minha senha')
    expect(await screen.findByRole('header', { name: 'Recuperar senha' })).toBeOnTheScreen()
    await digitar('Telefone', '11987654321')
    await tocar('Enviar código')

    expect(await screen.findByRole('header', { name: 'Digite o código' })).toBeOnTheScreen()
    await digitar('Código', '654321')
    await digitar('Nova senha', 'senha-nova-1')
    await digitar('Repita a nova senha', 'senha-nova-1')
    await tocar('Salvar e entrar')

    expect(await screen.findByText('Olá, Carlos Lima')).toBeOnTheScreen()
    expect(corpos).toEqual([
      { telefone: '11987654321' },
      { telefone: '11987654321', codigo: '654321', novaSenha: 'senha-nova-1', canal: 'APP' },
    ])
  })

  it('LIMITE_ENVIO mostra a espera e continua no passo do telefone', async () => {
    servidor.use(http.post(rota('/v1/auth/recuperacao'), () => problema(429, 'LIMITE_ENVIO')))
    await abrir('/recuperacao')

    await digitar('Telefone', '11987654321')
    await tocar('Enviar código')

    expect(
      await screen.findByText(
        'Um código já foi enviado há pouco. Espere um minuto para pedir outro.',
      ),
    ).toBeOnTheScreen()
    expect(screen.getByRole('header', { name: 'Recuperar senha' })).toBeOnTheScreen()
  })
})

describe('sair', () => {
  it('encerra a sessão na API e no aparelho e volta para o login', async () => {
    let autorizacaoDoLogout: string | null = null
    contaLogada()
    servidor.use(
      http.post(rota('/v1/auth/logout'), ({ request }) => {
        autorizacaoDoLogout = request.headers.get('Authorization')
        return new HttpResponse(null, { status: 204 })
      }),
    )
    await iniciarSessao(sessao(1))
    await abrir('/')

    await screen.findByText('Olá, Carlos Lima')
    await tocar('Sair')

    expect(await screen.findByRole('header', { name: 'Entrar' })).toBeOnTheScreen()
    expect(autorizacaoDoLogout).toBe('Bearer acesso-1')
    expect(tokenDeAcesso()).toBeNull()
  })

  it('ao sair, apaga os dados do cliente: quem entra depois no mesmo aparelho não vê a conta anterior', async () => {
    const outraConta = { id: 8, nome: 'Ana Souza', telefone: '+5511912345678', perfis: ['CLIENTE'] }
    servidor.use(
      http.get(rota('/v1/me'), ({ request }) => {
        const autorizacao = request.headers.get('Authorization')
        if (autorizacao === 'Bearer acesso-1') return json(exemplos.cliente)
        if (autorizacao === 'Bearer acesso-2') return json(outraConta)
        return problema(401, 'NAO_AUTENTICADO')
      }),
      http.post(rota('/v1/auth/logout'), () => new HttpResponse(null, { status: 204 })),
      http.post(rota('/v1/auth/login'), () => json(sessao(2))),
      http.get(rota('/v1/me/agendamentos'), () => json(exemplos.semAgendamentos)),
    )
    await iniciarSessao(sessao(1))
    await abrir('/')

    await screen.findByText('Olá, Carlos Lima')
    await tocar('Sair')
    await screen.findByRole('header', { name: 'Entrar' })
    await digitar('Telefone', '(11) 91234-5678')
    await digitar('Senha', 'senha-da-ana')
    await tocar('Entrar')

    expect(await screen.findByText('Olá, Ana Souza')).toBeOnTheScreen()
    expect(screen.queryByText('Olá, Carlos Lima')).not.toBeOnTheScreen()
  })

  it('sai do aparelho mesmo sem resposta da API', async () => {
    contaLogada()
    servidor.use(http.post(rota('/v1/auth/logout'), () => HttpResponse.error()))
    await iniciarSessao(sessao(1))
    await abrir('/')

    await screen.findByText('Olá, Carlos Lima')
    await tocar('Sair')

    await waitFor(() => expect(estadoDaSessao()).toBe('anonimo'))
    expect(await screen.findByRole('header', { name: 'Entrar' })).toBeOnTheScreen()
  })
})
