import { screen, waitFor } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderizarApp } from '@/testes/renderizar'
import { exemplos, problema, servidor, sessaoCom } from '@/testes/servidor'
import { dadosDaConta, schemaDaTroca } from './viewmodels/conta'

const comTelefone = { ...exemplos.barbeiro, telefone: '+5511987654321' }

async function preencher(
  usuario: ReturnType<typeof renderizarApp>['usuario'],
  atual: string,
  nova: string,
  confirmacao = nova,
) {
  await usuario.type(await screen.findByLabelText('Senha atual'), atual)
  await usuario.type(screen.getByLabelText('Nova senha'), nova)
  await usuario.type(screen.getByLabelText('Repita a nova senha'), confirmacao)
  await usuario.click(screen.getByRole('button', { name: 'Trocar senha' }))
}

describe('schemaDaTroca', () => {
  it('senha atual, nova de 8 a 128 e confirmação igual', () => {
    const valido = { senhaAtual: 'atual', novaSenha: 'nova-senha', confirmacao: 'nova-senha' }
    expect(schemaDaTroca.safeParse(valido).success).toBe(true)
    const erros = (dados: object) =>
      schemaDaTroca.safeParse({ ...valido, ...dados }).error?.issues.map((i) => i.message)
    expect(erros({ senhaAtual: '' })).toEqual(['Informe a senha atual.'])
    expect(erros({ novaSenha: '1234567', confirmacao: '1234567' })).toEqual([
      'Use de 8 a 128 caracteres.',
    ])
    expect(erros({ novaSenha: 'x'.repeat(129), confirmacao: 'x'.repeat(129) })).toEqual([
      'Use de 8 a 128 caracteres.',
    ])
    expect(erros({ confirmacao: 'outra-senha' })).toEqual(['As senhas não são iguais.'])
  })
})

describe('dadosDaConta', () => {
  it('telefone formatado e só os perfis da equipe, na ordem do menu', () => {
    expect(
      dadosDaConta({
        id: 1,
        nome: 'Dono',
        telefone: '+5511987654321',
        perfis: ['CLIENTE', 'BARBEIRO', 'ADMIN'],
      }),
    ).toEqual({ nome: 'Dono', telefone: '(11) 98765-4321', perfis: ['Admin', 'Barbeiro'] })
  })
})

describe('/conta', () => {
  it('mostra os dados e troca a senha, limpando o formulário', async () => {
    sessaoCom(comTelefone)
    const corpos: unknown[] = []
    servidor.use(
      http.put('/v1/me/senha', async ({ request }) => {
        corpos.push(await request.json())
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { usuario } = renderizarApp('/conta')

    expect(await screen.findByText('João Lima', { selector: 'dd' })).toBeInTheDocument()
    expect(screen.getByText('(11) 98765-4321')).toBeInTheDocument()
    expect(screen.queryByLabelText('Unidade')).not.toBeInTheDocument()

    await preencher(usuario, 'senha-atual', 'senha-nova-1')

    expect(await screen.findByText('Senha trocada')).toBeInTheDocument()
    expect(corpos).toEqual([{ senhaAtual: 'senha-atual', novaSenha: 'senha-nova-1' }])
    await waitFor(() => expect(screen.getByLabelText('Senha atual')).toHaveValue(''))
    expect(screen.getByLabelText('Nova senha')).toHaveValue('')
  })

  it('senha atual errada aparece no próprio campo', async () => {
    sessaoCom(comTelefone)
    servidor.use(http.put('/v1/me/senha', () => problema(422, 'SENHA_ATUAL_INCORRETA')))
    const { usuario } = renderizarApp('/conta')

    await preencher(usuario, 'errada', 'senha-nova-1')

    expect(await screen.findByText('A senha atual não confere.')).toBeInTheDocument()
    expect(screen.getByLabelText('Senha atual')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByLabelText('Nova senha')).toHaveValue('senha-nova-1')
  })

  it('LIMITE_TENTATIVAS vira toast', async () => {
    sessaoCom(comTelefone)
    servidor.use(http.put('/v1/me/senha', () => problema(429, 'LIMITE_TENTATIVAS')))
    const { usuario } = renderizarApp('/conta')

    await preencher(usuario, 'errada', 'senha-nova-1')

    expect(await screen.findByText('Muitas tentativas')).toBeInTheDocument()
  })

  it('confirmação diferente não envia', async () => {
    sessaoCom(comTelefone)
    let enviou = false
    servidor.use(
      http.put('/v1/me/senha', () => {
        enviou = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { usuario } = renderizarApp('/conta')

    await preencher(usuario, 'senha-atual', 'senha-nova-1', 'senha-nova-2')

    expect(await screen.findByText('As senhas não são iguais.')).toBeInTheDocument()
    expect(enviou).toBe(false)
  })

  it('mostrar senhas troca o tipo dos três campos', async () => {
    sessaoCom(comTelefone)
    const { usuario } = renderizarApp('/conta')

    const atual = await screen.findByLabelText('Senha atual')
    expect(atual).toHaveAttribute('type', 'password')
    await usuario.click(screen.getByLabelText('Mostrar senhas'))
    expect(atual).toHaveAttribute('type', 'text')
    expect(screen.getByLabelText('Repita a nova senha')).toHaveAttribute('type', 'text')
  })

  it('sair encerra a sessão e volta ao login', async () => {
    sessaoCom(comTelefone)
    let saiu = false
    servidor.use(
      http.post('/v1/auth/logout', () => {
        saiu = true
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { usuario, roteador } = renderizarApp('/conta')

    const secao = await screen.findByRole('region', { name: 'Sair' })
    await usuario.click(secao.querySelector('button')!)

    await waitFor(() => expect(roteador.state.location.pathname).toBe('/login'))
    expect(saiu).toBe(true)
  })
})
