import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { exemplos, json, problema, servidor } from '@/testes/servidor'
import { api, exigir } from './api'
import { ErroDaApi } from './erros'
import { aoEncerrarSessao } from './sessao'

function sessaoQueVence() {
  let acessoValido = false
  const renovacoes: Request[] = []
  servidor.use(
    http.get('/v1/me', () =>
      acessoValido ? json(exemplos.admin) : problema(401, 'NAO_AUTENTICADO'),
    ),
    http.post('/v1/auth/renovacao', ({ request }) => {
      renovacoes.push(request)
      acessoValido = true
      document.cookie = 'XSRF-TOKEN=token-novo; path=/'
      return new HttpResponse(null, { status: 204 })
    }),
  )
  return renovacoes
}

describe('transporte da sessão', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('envia X-XSRF-TOKEN lido do cookie em POST, e não em GET', async () => {
    document.cookie = 'XSRF-TOKEN=abc-123; path=/'
    const cabecalhos: Record<string, string | null> = {}
    servidor.use(
      http.get('/v1/me', ({ request }) => {
        cabecalhos.get = request.headers.get('X-XSRF-TOKEN')
        return json(exemplos.admin)
      }),
      http.post('/v1/auth/logout', ({ request }) => {
        cabecalhos.post = request.headers.get('X-XSRF-TOKEN')
        return new HttpResponse(null, { status: 204 })
      }),
    )
    await exigir(api.GET('/v1/me'))
    await exigir(api.POST('/v1/auth/logout'))
    expect(cabecalhos.post).toBe('abc-123')
    expect(cabecalhos.get).toBeNull()
  })

  it('três requisições com 401 ao mesmo tempo fazem uma única renovação e são repetidas', async () => {
    document.cookie = 'XSRF-TOKEN=token-velho; path=/'
    const renovacoes = sessaoQueVence()

    const respostas = await Promise.all([
      exigir(api.GET('/v1/me')),
      exigir(api.GET('/v1/me')),
      exigir(api.GET('/v1/me')),
    ])

    expect(renovacoes).toHaveLength(1)
    expect(renovacoes[0]?.headers.get('X-XSRF-TOKEN')).toBe('token-velho')
    expect(respostas.map((r) => r.nome)).toEqual(['Ana Paula', 'Ana Paula', 'Ana Paula'])
  })

  it('repete a requisição com o CSRF novo, porque a renovação troca o cookie', async () => {
    document.cookie = 'XSRF-TOKEN=token-velho; path=/'
    let acessoValido = false
    const csrfDasTentativas: (string | null)[] = []
    servidor.use(
      http.post('/v1/auth/renovacao', () => {
        acessoValido = true
        document.cookie = 'XSRF-TOKEN=token-novo; path=/'
        return new HttpResponse(null, { status: 204 })
      }),
      http.post('/v1/servicos', ({ request }) => {
        csrfDasTentativas.push(request.headers.get('X-XSRF-TOKEN'))
        return acessoValido ? json(exemplos.corte, 201) : problema(401, 'NAO_AUTENTICADO')
      }),
    )
    await exigir(
      api.POST('/v1/servicos', {
        body: { nome: 'Corte', duracaoMinutos: 30, precoReferencia: '45.00' },
      }),
    )
    expect(csrfDasTentativas).toEqual(['token-velho', 'token-novo'])
  })

  it('renovação recusada encerra a sessão uma vez e devolve o 401', async () => {
    const encerrou = vi.fn()
    const cancelar = aoEncerrarSessao(encerrou)
    servidor.use(
      http.get('/v1/me', () => problema(401, 'NAO_AUTENTICADO')),
      http.post('/v1/auth/renovacao', () => problema(401, 'SESSAO_INVALIDA')),
    )
    const erro = await exigir(api.GET('/v1/me')).catch((e: unknown) => e)
    cancelar()
    expect(erro).toBeInstanceOf(ErroDaApi)
    expect((erro as ErroDaApi).status).toBe(401)
    expect(encerrou).toHaveBeenCalledTimes(1)
  })

  it('401 no login é a resposta final, sem tentar renovar', async () => {
    const renovacao = vi.fn()
    servidor.use(
      http.post('/v1/auth/login', () => problema(401, 'CREDENCIAIS_INVALIDAS')),
      http.post('/v1/auth/renovacao', () => {
        renovacao()
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const erro = await exigir(
      api.POST('/v1/auth/login', {
        body: { telefone: '11999990000', senha: 'x', canal: 'PAINEL' },
      }),
    ).catch((e: unknown) => e)
    expect((erro as ErroDaApi).codigo).toBe('CREDENCIAIS_INVALIDAS')
    expect(renovacao).not.toHaveBeenCalled()
  })

  it('coordena as abas com navigator.locks e não renova de novo se outra aba já renovou', async () => {
    const pedidos: string[] = []
    let outraAbaRenovou = false
    vi.stubGlobal('navigator', {
      ...navigator,
      locks: {
        request: async (nome: string, executar: () => Promise<unknown>) => {
          pedidos.push(nome)
          // Simula outra aba que renovou enquanto esta esperava a trava.
          if (outraAbaRenovou) localStorage.setItem('bladeflow.renovadoEm', String(Date.now() + 1))
          return executar()
        },
      },
    })
    const renovacoes = sessaoQueVence()

    await exigir(api.GET('/v1/me'))
    expect(pedidos).toEqual(['bladeflow-refresh'])
    expect(renovacoes).toHaveLength(1)

    // Segunda vez: o acesso volta a vencer, e outra aba renova primeiro.
    outraAbaRenovou = true
    let primeira = true
    servidor.use(
      http.get('/v1/me', () => {
        if (primeira) {
          primeira = false
          return problema(401, 'NAO_AUTENTICADO')
        }
        return json(exemplos.admin)
      }),
    )
    await exigir(api.GET('/v1/me'))
    expect(pedidos).toHaveLength(2)
    expect(renovacoes).toHaveLength(1)
  })
})
