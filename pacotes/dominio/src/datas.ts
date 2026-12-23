// Datas sempre em America/Sao_Paulo, nunca no fuso do aparelho (ADR-0004).
import { TZDate, tz } from '@date-fns/tz'
import { format, parseISO } from 'date-fns'
import { ptBR } from 'date-fns/locale'

export const FUSO = 'America/Sao_Paulo'
const emSaoPaulo = { in: tz(FUSO), locale: ptBR }

/** Instante ISO (`2026-12-04T13:30:00Z`) → `04/12/2026 10:30`. */
export function formatarDataHora(iso: string): string {
  return format(parseISO(iso), 'dd/MM/yyyy HH:mm', emSaoPaulo)
}

/** Instante ISO → `10:30` no horário de São Paulo. */
export function formatarHora(iso: string): string {
  return format(parseISO(iso), 'HH:mm', emSaoPaulo)
}

/** Data civil (`2026-12-04`) → `04/12/2026`. */
export function formatarData(dataCivil: string): string {
  const [ano, mes, dia] = partesDaData(dataCivil)
  return `${String(dia).padStart(2, '0')}/${String(mes).padStart(2, '0')}/${ano}`
}

/** Data civil → `Sexta-feira, 4 de dezembro`. */
export function formatarDataPorExtenso(dataCivil: string): string {
  const [ano, mes, dia] = partesDaData(dataCivil)
  const texto = format(new TZDate(ano, mes - 1, dia, 12, FUSO), "EEEE, d 'de' MMMM", emSaoPaulo)
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}

/** Data civil de hoje em São Paulo (`2026-12-04`), qualquer que seja o fuso do aparelho. */
export function hojeEmSaoPaulo(agora: Date = new Date()): string {
  return format(agora, 'yyyy-MM-dd', emSaoPaulo)
}

/** Hora de parede de agora em São Paulo, em minutos desde a meia-noite. */
export function minutosDoDiaEmSaoPaulo(agora: Date = new Date()): number {
  const [h, m] = format(agora, 'HH:mm', emSaoPaulo).split(':').map(Number)
  return (h ?? 0) * 60 + (m ?? 0)
}

/**
 * Data civil e hora de parede em São Paulo → instante ISO com o deslocamento
 * (`2026-12-04T10:00:00.000-03:00`), como a API espera nos bloqueios.
 */
export function instanteEmSaoPaulo(dataCivil: string, hora: string): string {
  const [ano, mes, dia] = partesDaData(dataCivil)
  const [h, m] = hora.split(':').map(Number)
  if (h === undefined || m === undefined || Number.isNaN(h) || Number.isNaN(m)) {
    throw new Error('hora inválida')
  }
  return new TZDate(ano, mes - 1, dia, h, m, FUSO).toISOString()
}

/** Instante ISO → data civil em São Paulo (`2026-12-04`). */
export function dataCivilEmSaoPaulo(iso: string): string {
  return format(parseISO(iso), 'yyyy-MM-dd', emSaoPaulo)
}

function partesDaData(dataCivil: string): [number, number, number] {
  const partes = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dataCivil)
  if (!partes) throw new Error('data civil inválida')
  return [Number(partes[1]), Number(partes[2]), Number(partes[3])]
}

/** Data civil somada de `dias` (`2026-12-04` + 1 → `2026-12-05`). */
export function somarDias(dataCivil: string, dias: number): string {
  const [ano, mes, dia] = dataCivil.split('-').map(Number)
  const d = new Date(Date.UTC(ano ?? 0, (mes ?? 1) - 1, (dia ?? 1) + dias))
  return d.toISOString().slice(0, 10)
}

/**
 * Data civil somada de `meses`, como o `plusMonths` da API: no mês sem o dia, fica o último dia
 * (`2026-01-31` + 1 → `2026-02-28`). O horizonte da reserva vai até hoje + 1 mês (SPEC 4.1).
 */
export function somarMeses(dataCivil: string, meses: number): string {
  const [ano, mes, dia] = partesDaData(dataCivil)
  const alvo = new Date(Date.UTC(ano, mes - 1 + meses, 1))
  const ultimoDia = new Date(
    Date.UTC(alvo.getUTCFullYear(), alvo.getUTCMonth() + 1, 0),
  ).getUTCDate()
  alvo.setUTCDate(Math.min(dia, ultimoDia))
  return alvo.toISOString().slice(0, 10)
}

/** Data civil → rótulo curto do dia (`2026-12-23` → `qua, 23/12`), para a lista de dias. */
export function formatarDiaCurto(dataCivil: string): string {
  const [ano, mes, dia] = partesDaData(dataCivil)
  return format(new TZDate(ano, mes - 1, dia, 12, FUSO), 'EEEEEE, dd/MM', emSaoPaulo)
}
