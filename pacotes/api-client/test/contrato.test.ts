// Regressão do lado do cliente para os defeitos do contrato corrigidos no PR #8 (o par da API é o
// OpenApiExportIT): o principal como parâmetro `usuario`, operações sem resposta 2xx, `*/*` no
// lugar de `application/json` e erros com o schema de sucesso.
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, expectTypeOf, it } from 'vitest'
import type { Esquemas, paths } from '../src'

type Conteudo = Record<string, { schema?: { $ref?: string } }>
type Operacao = {
  parameters?: Array<{ name: string }>
  responses: Record<string, { content?: Conteudo }>
}
type Documento = { paths: Record<string, Record<string, Operacao>> }

const contrato = JSON.parse(
  readFileSync(join(__dirname, '..', 'openapi.json'), 'utf8'),
) as Documento

const operacoes = Object.entries(contrato.paths).flatMap(([caminho, metodos]) =>
  Object.entries(metodos).map(([metodo, op]) => ({
    nome: `${metodo.toUpperCase()} ${caminho}`,
    op,
  })),
)

describe('contrato usado para gerar o cliente', () => {
  it('nenhuma operação pede o principal como parâmetro', () => {
    const comUsuario = operacoes.filter(({ op }) =>
      (op.parameters ?? []).some((p) => p.name === 'usuario'),
    )
    expect(comUsuario.map((o) => o.nome)).toEqual([])
  })

  it('toda operação tem resposta de sucesso', () => {
    const semSucesso = operacoes.filter(
      ({ op }) => !Object.keys(op.responses).some((c) => c.startsWith('2')),
    )
    expect(semSucesso.map((o) => o.nome)).toEqual([])
  })

  it('nenhuma resposta usa */*, e os erros são Problem Details', () => {
    for (const { nome, op } of operacoes) {
      for (const [codigo, resposta] of Object.entries(op.responses)) {
        const tipos = Object.keys(resposta.content ?? {})
        expect(tipos, `${nome} ${codigo}`).not.toContain('*/*')
        if (/^[45]/.test(codigo) && resposta.content) {
          expect(tipos, `${nome} ${codigo}`).toEqual(['application/problem+json'])
          expect(resposta.content['application/problem+json']?.schema?.$ref).toBe(
            '#/components/schemas/ProblemDetail',
          )
        }
      }
    }
  })

  it('os tipos gerados expõem o sucesso em application/json', () => {
    expectTypeOf<paths['/v1/me']['get']['parameters']['query']>().toEqualTypeOf<undefined>()
    type Funcionamento =
      paths['/v1/unidades/{id}/funcionamento']['put']['responses'][200]['content']['application/json']
    expectTypeOf<Funcionamento>().toEqualTypeOf<Esquemas['IntervaloResposta'][]>()
    type Detalhe =
      paths['/v1/barbeiros/{id}']['get']['responses'][200]['content']['application/json']
    expectTypeOf<Detalhe>().toEqualTypeOf<Esquemas['BarbeiroDetalheResposta']>()
  })
})
