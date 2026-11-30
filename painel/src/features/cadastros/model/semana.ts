// Semana de funcionamento e jornada: espelha as regras da API (P33) para feedback imediato.
// A API decide: grade de 15 min, fim depois do início, sem sobreposição no mesmo dia
// (intervalos encostados são aceitos).
import { textos } from '../textos'
import type { Intervalo, IntervaloEnviado } from './cadastros'

export interface LinhaDaSemana {
  chave: string
  diaSemana: number
  inicio: string
  fim: string
}

let sequencia = 0
export function novaChave(): string {
  sequencia += 1
  return `linha-${sequencia}`
}

export function minutos(hora: string): number | null {
  const partes = /^(\d{2}):(\d{2})$/.exec(hora)
  if (!partes) return null
  return Number(partes[1]) * 60 + Number(partes[2])
}

export function naGrade(hora: string): boolean {
  const m = minutos(hora)
  return m !== null && m % 15 === 0
}

export function deResposta(intervalos: readonly Intervalo[] | undefined): LinhaDaSemana[] {
  return (intervalos ?? []).map((i) => ({
    chave: novaChave(),
    diaSemana: i.diaSemana ?? 1,
    inicio: i.inicio ?? '',
    fim: i.fim ?? '',
  }))
}

export function paraEnvio(linhas: readonly LinhaDaSemana[]): IntervaloEnviado[] {
  return [...linhas]
    .sort((a, b) => a.diaSemana - b.diaSemana || a.inicio.localeCompare(b.inicio))
    .map(({ diaSemana, inicio, fim }) => ({ diaSemana, inicio, fim }))
}

/** Primeiro problema da semana, ou null. */
export function validarSemana(linhas: readonly LinhaDaSemana[]): string | null {
  for (const linha of linhas) {
    if (!linha.inicio || !linha.fim) return textos.semana.erroVazio
    if (!naGrade(linha.inicio) || !naGrade(linha.fim)) return textos.semana.erroGrade
    if ((minutos(linha.fim) ?? 0) <= (minutos(linha.inicio) ?? 0)) {
      return textos.semana.erroFimAntesDoInicio
    }
  }
  for (let dia = 1; dia <= 7; dia++) {
    const doDia = linhas
      .filter((l) => l.diaSemana === dia)
      .map((l) => [minutos(l.inicio) ?? 0, minutos(l.fim) ?? 0] as const)
      .sort((a, b) => a[0] - b[0])
    for (let i = 1; i < doDia.length; i++) {
      const anterior = doDia[i - 1]
      const atual = doDia[i]
      if (anterior && atual && atual[0] < anterior[1]) return textos.semana.erroSobreposto
    }
  }
  return null
}

/** "Seg a Sex 09:00–19:00 · Sáb 09:00–14:00": dias seguidos com os mesmos horários juntos. */
export function resumoDaSemana(intervalos: readonly Intervalo[] | undefined): string {
  const porDia = new Map<number, string>()
  for (const i of [...(intervalos ?? [])].sort((a, b) =>
    (a.inicio ?? '').localeCompare(b.inicio ?? ''),
  )) {
    const dia = i.diaSemana ?? 0
    const faixa = `${i.inicio}–${i.fim}`
    porDia.set(dia, porDia.has(dia) ? `${porDia.get(dia)}, ${faixa}` : faixa)
  }
  if (porDia.size === 0) return textos.semana.semHorario
  const grupos: { de: number; ate: number; horarios: string }[] = []
  for (let dia = 1; dia <= 7; dia++) {
    const horarios = porDia.get(dia)
    if (!horarios) continue
    const ultimo = grupos[grupos.length - 1]
    if (ultimo && ultimo.ate === dia - 1 && ultimo.horarios === horarios) ultimo.ate = dia
    else grupos.push({ de: dia, ate: dia, horarios })
  }
  const curto = (dia: number) => textos.semana.diasCurtos[dia - 1] ?? ''
  return grupos
    .map((g) =>
      g.de === g.ate
        ? `${curto(g.de)} ${g.horarios}`
        : `${curto(g.de)} a ${curto(g.ate)} ${g.horarios}`,
    )
    .join(' · ')
}
