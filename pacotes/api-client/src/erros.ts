// Erros da API em Problem Details (RFC 9457) com `codigo` (docs/padroes/api.md), comuns ao painel
// e ao app. O contrato ainda não descreve o corpo dos erros, então ele é validado aqui em tempo
// de execução.
import { z } from 'zod'

export const MENSAGEM_GENERICA = 'Não foi possível concluir. Tente de novo.'

export const problemaSchema = z.object({
  codigo: z.string(),
  detail: z.string().optional(),
  status: z.number().optional(),
  erros: z.array(z.object({ campo: z.string(), mensagem: z.string() })).optional(),
})

export type Problema = z.infer<typeof problemaSchema>

/** Resposta de erro da API (status não 2xx). */
export class ErroDaApi extends Error {
  readonly status: number
  readonly problema: Problema | null

  constructor(status: number, corpo: unknown) {
    const lido = problemaSchema.safeParse(corpo)
    const problema = lido.success ? lido.data : null
    super(problema?.codigo ?? `HTTP_${status}`)
    this.name = 'ErroDaApi'
    this.status = status
    this.problema = problema
  }

  get codigo(): string | null {
    return this.problema?.codigo ?? null
  }
}

/** Texto de um código de erro: título do toast e explicação opcional. */
export interface TextoDeErro {
  titulo: string
  mensagem?: string
}

/** Mapa `codigo → texto`, um por feature, em `textos.ts`. */
export type MapaDeErros = Record<string, TextoDeErro>

/**
 * Texto para mostrar ao usuário. Sem mapa para o código, usa a mensagem genérica; nunca mostra
 * detalhe técnico. Em `VALIDACAO`, a mensagem do primeiro campo vem da API (já em português).
 */
export function textoDoErro(erro: unknown, mapa: MapaDeErros): TextoDeErro {
  if (erro instanceof ErroDaApi && erro.codigo) {
    const doMapa = mapa[erro.codigo]
    if (doMapa) return doMapa
    if (erro.codigo === 'VALIDACAO') {
      const primeiro = erro.problema?.erros?.[0]
      return { titulo: 'Confira os campos', mensagem: primeiro?.mensagem ?? erro.problema?.detail }
    }
  }
  return { titulo: MENSAGEM_GENERICA }
}

/** Erros de campo de um `VALIDACAO` (`campo → mensagem`). */
export function errosDeCampo(erro: unknown): Record<string, string> {
  if (!(erro instanceof ErroDaApi) || erro.codigo !== 'VALIDACAO') return {}
  const resultado: Record<string, string> = {}
  for (const { campo, mensagem } of erro.problema?.erros ?? []) {
    resultado[campo] ??= mensagem
  }
  return resultado
}

interface Resultado<D> {
  data?: D
  error?: unknown
  response: Response
}

/** Devolve o corpo de sucesso ou lança `ErroDaApi` com o Problem Details. */
export async function exigir<D>(chamada: Promise<Resultado<D>>): Promise<D> {
  const { data, error, response } = await chamada
  if (!response.ok) throw new ErroDaApi(response.status, error)
  return data as D
}
