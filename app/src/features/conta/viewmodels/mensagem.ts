import { errosDeCampo, textoDoErro } from '@bladeflow/api-client'
import type { FieldValues, Path, UseFormReturn } from 'react-hook-form'
import { errosDaConta } from '../textos'

/** Texto de um erro da API em uma frase (título e explicação). */
export function mensagemDoErro(erro: unknown): string {
  const texto = textoDoErro(erro, errosDaConta)
  return texto.mensagem ? `${texto.titulo} ${texto.mensagem}` : texto.titulo
}

/**
 * Leva os erros de campo de um `VALIDACAO` para o formulário. Devolve `true` se algum campo do
 * formulário recebeu erro; senão, quem chamou mostra a mensagem geral.
 */
export function aplicarErrosDeCampo<T extends FieldValues>(
  erro: unknown,
  form: UseFormReturn<T>,
  campos: readonly Path<T>[],
): boolean {
  const daApi = errosDeCampo(erro)
  let aplicou = false
  for (const campo of campos) {
    const mensagem = daApi[campo]
    if (mensagem) {
      form.setError(campo, { message: mensagem })
      aplicou = true
    }
  }
  return aplicou
}
