// Peças comuns dos ViewModels dos Cadastros (sem JSX).
import { useMemo, useState } from 'react'
import type { FieldValues, Path, UseFormReturn } from 'react-hook-form'
import { toast } from 'sonner'
import { errosDeCampo, textoDoErro } from '@/lib/erros'
import type { Intervalo } from '../model/cadastros'
import {
  deResposta,
  novaChave,
  paraEnvio,
  validarSemana,
  type LinhaDaSemana,
} from '../model/semana'
import { errosDosCadastros, textos } from '../textos'

/** Toast de erro pelo `codigo` (mapa da feature + mensagem genérica de reserva). */
export function avisarErro(erro: unknown) {
  const texto = textoDoErro(erro, errosDosCadastros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

/**
 * Mostra no formulário os erros de campo de um `VALIDACAO` cujos nomes existem nele; o resto vai
 * para o toast. Devolve true se algum campo recebeu erro.
 */
export function mostrarErroNoFormulario<T extends FieldValues>(
  form: UseFormReturn<T>,
  erro: unknown,
  campos: readonly Path<T>[],
): boolean {
  const porCampo = errosDeCampo(erro)
  let algum = false
  for (const campo of campos) {
    const mensagem = porCampo[campo]
    if (mensagem) {
      form.setError(campo, { type: 'api', message: mensagem })
      algum = true
    }
  }
  if (!algum) avisarErro(erro)
  return algum
}

/** Erro de uma lista semanal vindo da API: mensagem para mostrar junto da semana. */
export function erroDaSemanaDaApi(erro: unknown): string {
  const porCampo = errosDeCampo(erro)
  const primeiro = Object.values(porCampo)[0]
  if (primeiro) return primeiro
  return textoDoErro(erro, errosDosCadastros).titulo
}

export interface DiaDaSemana {
  diaSemana: number
  nome: string
  linhas: LinhaDaSemana[]
}

/** Edição de uma semana (funcionamento da unidade ou jornada do barbeiro). */
export function useEdicaoDeSemanaVM(inicial: readonly Intervalo[] | undefined) {
  const [linhas, setLinhas] = useState<LinhaDaSemana[]>(() => deResposta(inicial))
  const [erro, setErro] = useState<string | null>(null)

  // Dados novos da API (depois de salvar ou recarregar) substituem a edição local. Compara pelo
  // conteúdo, não pela referência: um array novo com os mesmos intervalos não reinicia a edição.
  const chaveDaOrigem = JSON.stringify(inicial ?? [])
  const [origem, setOrigem] = useState(chaveDaOrigem)
  if (origem !== chaveDaOrigem) {
    setOrigem(chaveDaOrigem)
    setLinhas(deResposta(inicial))
    setErro(null)
  }

  const dias = useMemo<DiaDaSemana[]>(
    () =>
      textos.semana.dias.map((nome, i) => ({
        diaSemana: i + 1,
        nome,
        linhas: linhas.filter((l) => l.diaSemana === i + 1),
      })),
    [linhas],
  )

  return {
    dias,
    erro,
    setErro,
    adicionar: (diaSemana: number) =>
      setLinhas((atual) => {
        const doDia = atual.filter((l) => l.diaSemana === diaSemana)
        const ultimo = doDia[doDia.length - 1]
        const inicio = ultimo ? ultimo.fim : '09:00'
        return [...atual, { chave: novaChave(), diaSemana, inicio, fim: ultimo ? '' : '18:00' }]
      }),
    remover: (chave: string) => setLinhas((atual) => atual.filter((l) => l.chave !== chave)),
    mudar: (chave: string, campo: 'inicio' | 'fim', valor: string) =>
      setLinhas((atual) => atual.map((l) => (l.chave === chave ? { ...l, [campo]: valor } : l))),
    /** Valida e devolve a lista para a API, ou null (com o erro na tela). */
    paraEnvio: () => {
      const problema = validarSemana(linhas)
      setErro(problema)
      return problema ? null : paraEnvio(linhas)
    },
  }
}

export type EdicaoDeSemanaVM = ReturnType<typeof useEdicaoDeSemanaVM>
