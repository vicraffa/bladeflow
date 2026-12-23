// Erros da API, comuns ao painel e ao app (movidos do painel para cá, ADR-0032).
import { describe, expect, it } from 'vitest'
import { ErroDaApi, MENSAGEM_GENERICA, errosDeCampo, exigir, textoDoErro } from '../src'

const mapa = { CODIGO_INVALIDO: { titulo: 'Código inválido.' } }

function resposta(status: number) {
  return new Response(null, { status })
}

describe('erros da API', () => {
  it('exigir devolve o corpo de sucesso', async () => {
    await expect(
      exigir(Promise.resolve({ data: { ok: 1 }, response: resposta(200) })),
    ).resolves.toEqual({
      ok: 1,
    })
  })

  it('exigir lança ErroDaApi com o código do Problem Details', async () => {
    const chamada = Promise.resolve({
      error: { codigo: 'CODIGO_INVALIDO', status: 422 },
      response: resposta(422),
    })
    await expect(exigir(chamada)).rejects.toMatchObject({ status: 422, codigo: 'CODIGO_INVALIDO' })
  })

  it('textoDoErro usa o mapa, a mensagem do campo em VALIDACAO ou a genérica', () => {
    expect(textoDoErro(new ErroDaApi(422, { codigo: 'CODIGO_INVALIDO' }), mapa)).toEqual({
      titulo: 'Código inválido.',
    })
    const validacao = new ErroDaApi(400, {
      codigo: 'VALIDACAO',
      erros: [{ campo: 'telefone', mensagem: 'Informe um telefone do Brasil.' }],
    })
    expect(textoDoErro(validacao, mapa)).toEqual({
      titulo: 'Confira os campos',
      mensagem: 'Informe um telefone do Brasil.',
    })
    expect(textoDoErro(new ErroDaApi(500, 'html de erro'), mapa)).toEqual({
      titulo: MENSAGEM_GENERICA,
    })
    expect(textoDoErro(new TypeError('rede'), mapa)).toEqual({ titulo: MENSAGEM_GENERICA })
  })

  it('errosDeCampo fica com a primeira mensagem de cada campo', () => {
    const erro = new ErroDaApi(400, {
      codigo: 'VALIDACAO',
      erros: [
        { campo: 'senha', mensagem: 'Curta.' },
        { campo: 'senha', mensagem: 'Outra.' },
      ],
    })
    expect(errosDeCampo(erro)).toEqual({ senha: 'Curta.' })
    expect(errosDeCampo(new ErroDaApi(401, { codigo: 'CREDENCIAIS_INVALIDAS' }))).toEqual({})
  })
})
