// Visões Semana e Mês da Agenda (painel-v1.md): contagem por dia e barbeiro; um clique abre o Dia.
// Data, visão, unidade e barbeiro ficam na URL.
import { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router'
import { formatarDataPorExtenso, hojeEmSaoPaulo } from '@bladeflow/dominio'
import { useBarbeiros } from '@/features/cadastros/model/cadastros'
import { useAgendaDoPeriodo } from '../model/agenda'
import {
  andar,
  barbeirosDoDia,
  contarPorDia,
  diasDaVisao,
  diasDaSemana,
  nomesDosDias,
  numeroDoDia,
  rotuloCurto,
  semanasDoMes,
  tituloDaSemana,
  tituloDoMes,
  type Visao,
} from '../model/periodo'
import { textos } from '../textos'
import type { PedidoDeNovo } from './useAgendaDoDiaVM'
import { useUnidadeDaAgenda } from './useUnidadeDaAgenda'

const DATA = /^\d{4}-\d{2}-\d{2}$/
/** `Seg` … `Dom`, para o cabeçalho do calendário. */
export const NOMES_DOS_DIAS = nomesDosDias
/** No Mês, quantos barbeiros cabem no dia antes do "+N". */
export const BARBEIROS_NO_DIA = 3

/** Visão da URL (`visao=semana|mes`; sem ela, Dia) e a troca de visão, mantendo a data. */
export function useVisaoDaAgenda() {
  const [parametros, setParametros] = useSearchParams()
  const daUrl = parametros.get('visao')
  const visao: Visao = daUrl === 'semana' || daUrl === 'mes' ? daUrl : 'dia'
  return {
    visao,
    mudarVisao: (nova: Visao) =>
      setParametros((atual) => {
        const novos = new URLSearchParams(atual)
        if (nova === 'dia') novos.delete('visao')
        else novos.set('visao', nova)
        return novos
      }),
  }
}

export interface DiaDoMes {
  data: string
  numero: number
  ehHoje: boolean
  total: number
  barbeiros: { nome: string; quantidade: number }[]
  mais: number
  porExtenso: string
  resumo: string
}

export function useAgendaDoPeriodoVM(visao: Exclude<Visao, 'dia'>) {
  const [parametros, setParametros] = useSearchParams()
  const daAgenda = useUnidadeDaAgenda()
  const { unidadeId } = daAgenda
  const hoje = hojeEmSaoPaulo()
  const daUrl = parametros.get('data')
  const data = daUrl && DATA.test(daUrl) ? daUrl : hoje

  const dias = diasDaVisao(visao, data)
  const inicio = dias[0] ?? data
  const fim = dias[dias.length - 1] ?? data
  const periodo = useAgendaDoPeriodo(unidadeId, inicio, fim)
  const barbeiros = useBarbeiros(unidadeId)
  const [novo, setNovo] = useState<PedidoDeNovo | null>(null)

  const contagem = useMemo(
    () => contarPorDia(periodo.data ?? [], barbeiros.data ?? [], dias, textos.status.SEM_BARBEIRO),
    // `dias` muda junto com início e fim.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [periodo.data, barbeiros.data, inicio, fim],
  )

  const mudar = (muda: (p: URLSearchParams) => void) =>
    setParametros((atual) => {
      const novos = new URLSearchParams(atual)
      muda(novos)
      return novos
    })
  const irPara = (nova: string | null) =>
    mudar((p) => {
      if (nova) p.set('data', nova)
      else p.delete('data')
    })

  const resumoDoDia = (dia: string) => textos.periodo.agendamentos(contagem.totalPorDia[dia] ?? 0)

  const semana = diasDaSemana(data).map((dia) => ({
    data: dia,
    rotulo: rotuloCurto(dia),
    porExtenso: formatarDataPorExtenso(dia),
    ehHoje: dia === hoje,
    total: contagem.totalPorDia[dia] ?? 0,
    barbeiros: barbeirosDoDia(contagem, dia),
  }))

  const mes: (DiaDoMes | null)[][] = semanasDoMes(data).map((linha) =>
    linha.map((dia) => {
      if (!dia) return null
      const doDia = barbeirosDoDia(contagem, dia)
      return {
        data: dia,
        numero: numeroDoDia(dia),
        ehHoje: dia === hoje,
        total: contagem.totalPorDia[dia] ?? 0,
        barbeiros: doDia.slice(0, BARBEIROS_NO_DIA),
        mais: Math.max(0, doDia.length - BARBEIROS_NO_DIA),
        porExtenso: formatarDataPorExtenso(dia),
        resumo: resumoDoDia(dia),
      }
    }),
  )

  return {
    visao,
    data,
    titulo: visao === 'semana' ? tituloDaSemana(dias) : tituloDoMes(data),
    resumo: textos.periodo.agendamentos(contagem.total),
    contemHoje: dias.includes(hoje),
    nomeDaUnidade: daAgenda.nomeDaUnidade,
    unidadeId,
    semUnidade: daAgenda.semUnidade,
    escolhaAUnidade: daAgenda.escolhaAUnidade,
    carregando:
      daAgenda.carregandoUnidades ||
      (unidadeId != null && (periodo.isPending || barbeiros.isPending)),
    erro: periodo.isError || barbeiros.isError,
    linhas: contagem.linhas,
    totalPorDia: contagem.totalPorDia,
    total: contagem.total,
    semana,
    mes,
    anterior: () => irPara(andar(visao, data, -1)),
    proximo: () => irPara(andar(visao, data, 1)),
    irParaHoje: () => irPara(null),
    /** Abre o Dia na data; com barbeiro, ele vem selecionado (no celular, o chip). */
    abrirDia: (dia: string, barbeiroId?: string) =>
      mudar((p) => {
        p.delete('visao')
        p.set('data', dia)
        if (barbeiroId) p.set('barbeiro', barbeiroId)
        else p.delete('barbeiro')
      }),
    novo,
    abrirNovo: (pedido: PedidoDeNovo = { encaixe: false }) => setNovo(pedido),
    fecharNovo: () => setNovo(null),
    /** O Novo agendamento começa em hoje quando o período contém hoje; senão, no primeiro dia. */
    dataDoNovo: dias.includes(hoje) ? hoje : inicio,
  }
}

export type AgendaDoPeriodoVM = ReturnType<typeof useAgendaDoPeriodoVM>
