// Filtro dos Relatórios na URL (`?periodo=&de=&ate=&unidade=`): atalhos de período em datas de
// São Paulo, personalizado validado como na API (até 366 dias) e a unidade do topo.
import { useSearchParams } from 'react-router'
import { formatarData, hojeEmSaoPaulo } from '@bladeflow/dominio'
import { somarDias } from '@/features/agenda/model/montagem'
import type { FiltroDoRelatorio } from '../model/relatorios'
import { textos } from '../textos'

export const ATALHOS = ['hoje', '7dias', 'mes', 'mes-passado', 'personalizado'] as const
export type Atalho = (typeof ATALHOS)[number]
const DATA = /^\d{4}-\d{2}-\d{2}$/
const MAXIMO_DE_DIAS = 366

function diasEntre(de: string, ate: string) {
  return Math.round((Date.parse(`${ate}T12:00:00Z`) - Date.parse(`${de}T12:00:00Z`)) / 86_400_000)
}

/** Período do atalho a partir de hoje (São Paulo). */
export function periodoDoAtalho(atalho: Exclude<Atalho, 'personalizado'>, hoje: string) {
  const inicioDoMes = `${hoje.slice(0, 8)}01`
  switch (atalho) {
    case 'hoje':
      return { de: hoje, ate: hoje }
    case '7dias':
      return { de: somarDias(hoje, -6), ate: hoje }
    case 'mes':
      return { de: inicioDoMes, ate: hoje }
    case 'mes-passado': {
      const fim = somarDias(inicioDoMes, -1)
      return { de: `${fim.slice(0, 8)}01`, ate: fim }
    }
  }
}

/** Erro do período personalizado, ou null. */
export function erroDoPeriodo(de: string, ate: string): string | null {
  if (!DATA.test(de) || !DATA.test(ate)) return null
  if (ate < de) return textos.periodoInvalido
  if (diasEntre(de, ate) + 1 > MAXIMO_DE_DIAS) return textos.periodoLongo
  return null
}

export function useFiltroDoRelatorio(agora = new Date()) {
  const [parametros, setParametros] = useSearchParams()
  const hoje = hojeEmSaoPaulo(agora)
  const doUrl = parametros.get('periodo') as Atalho | null
  const atalho: Atalho = doUrl && ATALHOS.includes(doUrl) ? doUrl : 'mes'
  const deUrl = parametros.get('de') ?? ''
  const ateUrl = parametros.get('ate') ?? ''

  const periodo =
    atalho === 'personalizado'
      ? { de: DATA.test(deUrl) ? deUrl : hoje, ate: DATA.test(ateUrl) ? ateUrl : hoje }
      : periodoDoAtalho(atalho, hoje)
  const erro = atalho === 'personalizado' ? erroDoPeriodo(periodo.de, periodo.ate) : null
  const unidadeId = Number(parametros.get('unidade')) || undefined

  const mudar = (valores: Record<string, string | null>) =>
    setParametros(
      (atual) => {
        const novos = new URLSearchParams(atual)
        for (const [nome, valor] of Object.entries(valores)) {
          if (valor) novos.set(nome, valor)
          else novos.delete(nome)
        }
        return novos
      },
      { replace: true },
    )

  const filtro: FiltroDoRelatorio | null = erro
    ? null
    : { de: periodo.de, ate: periodo.ate, ...(unidadeId ? { unidadeId } : {}) }

  return {
    atalho,
    atalhos: ATALHOS.map((id) => ({ id, rotulo: textos.atalhos[id] })),
    de: periodo.de,
    ate: periodo.ate,
    erro,
    filtro,
    resumo:
      periodo.de === periodo.ate
        ? formatarData(periodo.de)
        : `${formatarData(periodo.de)} a ${formatarData(periodo.ate)}`,
    /** Ao trocar para personalizado, começa no período que estava na tela. */
    escolherAtalho: (novo: Atalho) =>
      mudar(
        novo === 'personalizado'
          ? { periodo: novo, de: periodo.de, ate: periodo.ate }
          : { periodo: novo, de: null, ate: null },
      ),
    mudarDe: (de: string) => mudar({ periodo: 'personalizado', de, ate: periodo.ate }),
    mudarAte: (ate: string) => mudar({ periodo: 'personalizado', de: periodo.de, ate }),
    /** Parâmetros para levar às outras abas. */
    busca: parametros.toString(),
  }
}

export type FiltroDoRelatorioVM = ReturnType<typeof useFiltroDoRelatorio>
