// Montagem das visões Semana e Mês: contagem de agendamentos por dia e barbeiro (painel-v1.md).
// Funções puras sobre datas civis (`2026-12-14`) de São Paulo, sem React, testadas à parte.
import { dataCivilEmSaoPaulo, somarDias } from '@bladeflow/dominio'
import type { Agendamento } from '@/shared/model/agendamento'
import { SEM_BARBEIRO } from './montagem'

export type Visao = 'dia' | 'semana' | 'mes'

const MESES = [
  'janeiro',
  'fevereiro',
  'março',
  'abril',
  'maio',
  'junho',
  'julho',
  'agosto',
  'setembro',
  'outubro',
  'novembro',
  'dezembro',
]
const DIAS_DA_SEMANA = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom']

function partes(data: string): [number, number, number] {
  const [ano, mes, dia] = data.split('-').map(Number)
  return [ano ?? 0, mes ?? 1, dia ?? 1]
}

function civil(ano: number, mes: number, dia: number): string {
  return new Date(Date.UTC(ano, mes - 1, dia)).toISOString().slice(0, 10)
}

/** Dia da semana ISO: 1 = segunda … 7 = domingo. */
export function diaDaSemana(data: string): number {
  const [ano, mes, dia] = partes(data)
  const d = new Date(Date.UTC(ano, mes - 1, dia)).getUTCDay()
  return d === 0 ? 7 : d
}

/** Os 7 dias da semana (segunda a domingo) que contém `data`. */
export function diasDaSemana(data: string): string[] {
  const segunda = somarDias(data, 1 - diaDaSemana(data))
  return Array.from({ length: 7 }, (_, i) => somarDias(segunda, i))
}

/** Todos os dias do mês de `data`, do dia 1 ao último. */
export function diasDoMes(data: string): string[] {
  const [ano, mes] = partes(data)
  const ultimo = new Date(Date.UTC(ano, mes, 0)).getUTCDate()
  return Array.from({ length: ultimo }, (_, i) => civil(ano, mes, i + 1))
}

/** Semanas do calendário do mês (segunda a domingo); dias de fora do mês são `null`. */
export function semanasDoMes(data: string): (string | null)[][] {
  const dias = diasDoMes(data)
  const celulas: (string | null)[] = [
    ...Array.from({ length: diaDaSemana(dias[0] ?? data) - 1 }, () => null),
    ...dias,
  ]
  while (celulas.length % 7 !== 0) celulas.push(null)
  return Array.from({ length: celulas.length / 7 }, (_, i) => celulas.slice(i * 7, i * 7 + 7))
}

/** Mesma data `n` meses depois, presa ao último dia do mês (31/01 + 1 → 28/02). */
export function somarMeses(data: string, n: number): string {
  const [ano, mes, dia] = partes(data)
  const ultimo = new Date(Date.UTC(ano, mes - 1 + n + 1, 0)).getUTCDate()
  return civil(ano, mes + n, Math.min(dia, ultimo))
}

/** Dias que a visão mostra (no Dia, só a data). */
export function diasDaVisao(visao: Visao, data: string): string[] {
  if (visao === 'semana') return diasDaSemana(data)
  if (visao === 'mes') return diasDoMes(data)
  return [data]
}

/** Data do período anterior (`-1`) ou seguinte (`1`). */
export function andar(visao: Visao, data: string, passo: -1 | 1): string {
  if (visao === 'semana') return somarDias(data, 7 * passo)
  if (visao === 'mes') return somarMeses(data, passo)
  return somarDias(data, passo)
}

/** `14 a 20 de dezembro`, `29 de dezembro a 4 de janeiro` (anos diferentes levam o ano). */
export function tituloDaSemana(dias: string[]): string {
  const [a1, m1, d1] = partes(dias[0] ?? '')
  const [a2, m2, d2] = partes(dias[dias.length - 1] ?? '')
  const fim = `${d2} de ${MESES[m2 - 1]}`
  if (a1 !== a2) return `${d1} de ${MESES[m1 - 1]} de ${a1} a ${fim} de ${a2}`
  if (m1 !== m2) return `${d1} de ${MESES[m1 - 1]} a ${fim}`
  return `${d1} a ${fim}`
}

/** `Dezembro de 2026`. */
export function tituloDoMes(data: string): string {
  const [ano, mes] = partes(data)
  const nome = MESES[mes - 1] ?? ''
  return `${nome.charAt(0).toUpperCase()}${nome.slice(1)} de ${ano}`
}

/** `Seg` … `Dom`, na ordem do calendário. */
export const nomesDosDias = DIAS_DA_SEMANA

/** `Seg 14`. */
export function rotuloCurto(data: string): string {
  return `${DIAS_DA_SEMANA[diaDaSemana(data) - 1]} ${partes(data)[2]}`
}

/** Número do dia (`14`). */
export function numeroDoDia(data: string): number {
  return partes(data)[2]
}

export interface LinhaDoPeriodo {
  barbeiroId: string
  nome: string
  /** Agendamentos não cancelados por data civil. */
  porDia: Record<string, number>
  total: number
}

export interface ContagemDoPeriodo {
  linhas: LinhaDoPeriodo[]
  totalPorDia: Record<string, number>
  total: number
}

/**
 * Contagem por dia e barbeiro, sem os cancelados (a mesma conta do resumo do Dia). Linhas na ordem
 * do Dia: barbeiros ativos da unidade (mesmo sem agendamento), quem tem agendamento no período mas
 * saiu da unidade e, por último, "Sem barbeiro", quando houver.
 */
export function contarPorDia(
  agendamentos: Agendamento[],
  barbeirosDaUnidade: { id?: number; nome?: string }[],
  dias: string[],
  semBarbeiro: string,
): ContagemDoPeriodo {
  const noPeriodo = new Set(dias)
  const linhas = new Map<string, LinhaDoPeriodo>()
  const linha = (id: string, nome: string) => {
    const existente = linhas.get(id)
    if (existente) return existente
    const nova: LinhaDoPeriodo = { barbeiroId: id, nome, porDia: {}, total: 0 }
    linhas.set(id, nova)
    return nova
  }
  for (const b of barbeirosDaUnidade) linha(String(b.id), b.nome ?? '')

  const totalPorDia: Record<string, number> = {}
  let total = 0
  const semBarbeiroLinha: LinhaDoPeriodo = {
    barbeiroId: SEM_BARBEIRO,
    nome: semBarbeiro,
    porDia: {},
    total: 0,
  }
  for (const a of agendamentos) {
    if (a.status === 'CANCELADO' || !a.inicio) continue
    const dia = dataCivilEmSaoPaulo(a.inicio)
    if (!noPeriodo.has(dia)) continue
    const l =
      a.barbeiroId == null ? semBarbeiroLinha : linha(String(a.barbeiroId), a.barbeiroNome ?? '')
    l.porDia[dia] = (l.porDia[dia] ?? 0) + 1
    l.total += 1
    totalPorDia[dia] = (totalPorDia[dia] ?? 0) + 1
    total += 1
  }
  const resultado = [...linhas.values()]
  if (semBarbeiroLinha.total > 0) resultado.push(semBarbeiroLinha)
  return { linhas: resultado, totalPorDia, total }
}

/** Barbeiros com agendamento no dia, do que tem mais para o que tem menos (empate: ordem das linhas). */
export function barbeirosDoDia(
  contagem: ContagemDoPeriodo,
  dia: string,
): { barbeiroId: string; nome: string; quantidade: number }[] {
  return contagem.linhas
    .map((l) => ({ barbeiroId: l.barbeiroId, nome: l.nome, quantidade: l.porDia[dia] ?? 0 }))
    .filter((b) => b.quantidade > 0)
    .sort((a, b) => b.quantidade - a.quantidade)
}
