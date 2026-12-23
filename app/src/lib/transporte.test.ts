import { http, HttpResponse } from 'msw'
import { exemplos, json, problema, rota, servidor, sessao } from '@/testes/servidor'
import { api, exigir } from './api'
import { estadoDaSessao, iniciarSessao, tokenDeAcesso } from './sessao'

describe('transporte da sessão do app', () => {
  it('manda o token de acesso como Bearer', async () => {
    let autorizacao: string | null = null
    servidor.use(
      http.get(rota('/v1/me'), ({ request }) => {
        autorizacao = request.headers.get('Authorization')
        return json(exemplos.cliente)
      }),
    )
    await iniciarSessao(sessao(1))
    await exigir(api.GET('/v1/me'))
    expect(autorizacao).toBe('Bearer acesso-1')
  })

  it('renova uma única vez para requisições simultâneas e repete cada uma com o token novo', async () => {
    const renovacoes: unknown[] = []
    servidor.use(
      http.get(rota('/v1/me'), ({ request }) =>
        request.headers.get('Authorization') === 'Bearer acesso-2'
          ? json(exemplos.cliente)
          : problema(401, 'NAO_AUTENTICADO'),
      ),
      http.post(rota('/v1/auth/renovacao'), async ({ request }) => {
        renovacoes.push(await request.json())
        return json(sessao(2))
      }),
    )
    await iniciarSessao(sessao(1))

    const respostas = await Promise.all([
      exigir(api.GET('/v1/me')),
      exigir(api.GET('/v1/me')),
      exigir(api.GET('/v1/me')),
    ])

    expect(respostas.map((r) => r.nome)).toEqual(['Carlos Lima', 'Carlos Lima', 'Carlos Lima'])
    expect(renovacoes).toEqual([{ tokenRenovacao: 'renovacao-1' }])
    expect(tokenDeAcesso()).toBe('acesso-2')
  })

  it('renovação recusada encerra a sessão', async () => {
    servidor.use(
      http.get(rota('/v1/me'), () => problema(401, 'NAO_AUTENTICADO')),
      http.post(rota('/v1/auth/renovacao'), () => problema(401, 'SESSAO_INVALIDA')),
    )
    await iniciarSessao(sessao(1))

    await expect(exigir(api.GET('/v1/me'))).rejects.toMatchObject({ status: 401 })
    expect(estadoDaSessao()).toBe('anonimo')
    expect(tokenDeAcesso()).toBeNull()
  })

  it('falha de rede na renovação mantém a sessão', async () => {
    servidor.use(
      http.get(rota('/v1/me'), () => problema(401, 'NAO_AUTENTICADO')),
      http.post(rota('/v1/auth/renovacao'), () => HttpResponse.error()),
    )
    await iniciarSessao(sessao(1))

    await expect(exigir(api.GET('/v1/me'))).rejects.toMatchObject({ status: 401 })
    expect(estadoDaSessao()).toBe('autenticado')
  })

  it('401 do login não tenta renovar', async () => {
    let renovou = false
    servidor.use(
      http.post(rota('/v1/auth/login'), () => problema(401, 'CREDENCIAIS_INVALIDAS')),
      http.post(rota('/v1/auth/renovacao'), () => {
        renovou = true
        return json(sessao(2))
      }),
    )
    await iniciarSessao(sessao(1))

    await expect(
      exigir(api.POST('/v1/auth/login', { body: { telefone: 'x', senha: 'y', canal: 'APP' } })),
    ).rejects.toMatchObject({ codigo: 'CREDENCIAIS_INVALIDAS' })
    expect(renovou).toBe(false)
  })
})
