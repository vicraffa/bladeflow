// Montagem da agenda do dia a partir da API: funções puras, sem React, testadas à parte.
// Horas de parede de São Paulo em `HH:mm` (ADR-0004).
import { dataCivilEmSaoPaulo, formatarHora } from '@bladeflow/dominio'
import { emMinutos, paraHora } from '../grade'
import type {
  AgendamentoNaAgenda,
  ColunaDeBarbeiro,
  Faixa,
  ItemDaListaDoDia,
  StatusDoAgendamento,
  TipoDeEtiqueta,
} from '../tipos'
import type { Agendamento, Grade } from './agenda'

/** Coluna com o expediente, usado para achar os intervalos livres. */
export interface ColunaMontada extends ColunaDeBarbeiro {
  expediente: Faixa[]
}

export const SEM_BARBEIRO = 'sem-barbeiro'
const PADRAO: Faixa = { inicio: '08:00', fim: '20:00' }
const FIM_DO_DIA = '24:00'

/** Data civil somada de `dias` (`2026-12-04` + 1 → `2026-12-05`). */
export function somarDias(dataCivil: string, dias: number): string {
  const [ano, mes, dia] = dataCivil.split('-').map(Number)
  const d = new Date(Date.UTC(ano ?? 0, (mes ?? 1) - 1, (dia ?? 1) + dias))
  return d.toISOString().slice(0, 10)
}

/** Hora de parede de um instante, presa ao dia mostrado (o que passa da meia-noite é cortado). */
function horaNoDia(iso: string, data: string, lado: 'inicio' | 'fim'): string {
  const dia = dataCivilEmSaoPaulo(iso)
  if (dia < data) return '00:00'
  if (dia > data) return FIM_DO_DIA
  const hora = formatarHora(iso)
  return lado === 'fim' && hora === '00:00' ? FIM_DO_DIA : hora
}

export function statusNaAgenda(a: Agendamento): StatusDoAgendamento {
  if (a.status === 'AGENDADO' && a.barbeiroId == null) return 'SEM_BARBEIRO'
  return (a.status ?? 'AGENDADO') as StatusDoAgendamento
}

export function etiquetasDe(a: Agendamento): TipoDeEtiqueta[] {
  const etiquetas: TipoDeEtiqueta[] = []
  if (a.encaixe) etiquetas.push('ENCAIXE')
  if ((a.itens ?? []).some((i) => i.coberto)) etiquetas.push('ASSINATURA')
  if (a.semPreferencia) etiquetas.push('QUALQUER_UM')
  return etiquetas
}

export function paraCartao(a: Agendamento, data: string): AgendamentoNaAgenda {
  return {
    id: String(a.id),
    inicio: horaNoDia(a.inicio ?? '', data, 'inicio'),
    fim: horaNoDia(a.fim ?? '', data, 'fim'),
    cliente: a.clienteNome ?? '',
    servicos: (a.itens ?? []).map((i) => i.nome).join(', '),
    status: statusNaAgenda(a),
    etiquetas: etiquetasDe(a),
  }
}

/** Partes de `faixas` que não tocam `ocupados` (as duas listas no mesmo dia). */
export function subtrair(faixas: Faixa[], ocupados: Faixa[]): Faixa[] {
  const ordenados = [...ocupados].sort((a, b) => emMinutos(a.inicio) - emMinutos(b.inicio))
  const resultado: Faixa[] = []
  for (const f of faixas) {
    let cursor = emMinutos(f.inicio)
    const fim = emMinutos(f.fim)
    for (const o of ordenados) {
      const oi = emMinutos(o.inicio)
      const of = emMinutos(o.fim)
      if (of <= cursor || oi >= fim) continue
      if (oi > cursor) resultado.push({ inicio: paraHora(cursor), fim: paraHora(oi) })
      cursor = Math.max(cursor, of)
    }
    if (cursor < fim) resultado.push({ inicio: paraHora(cursor), fim: paraHora(fim) })
  }
  return resultado
}

function tocam(a: Faixa, b: Faixa): boolean {
  return emMinutos(a.inicio) < emMinutos(b.fim) && emMinutos(b.inicio) < emMinutos(a.fim)
}

/** Primeira e última hora cheia que cobrem funcionamento, expedientes e agendamentos. */
export function limitesDaGrade(grade: Grade | undefined, cartoes: AgendamentoNaAgenda[]): Faixa {
  const faixas: Faixa[] = [
    ...(grade?.funcionamento ?? []),
    ...(grade?.barbeiros ?? []).flatMap((b) => b.expediente ?? []),
    ...cartoes,
  ].map((f) => ({ inicio: f.inicio ?? '', fim: f.fim ?? '' }))
  if (faixas.length === 0) return PADRAO
  const inicio = Math.min(...faixas.map((f) => emMinutos(f.inicio)))
  const fim = Math.max(...faixas.map((f) => emMinutos(f.fim)))
  return {
    inicio: paraHora(Math.floor(inicio / 60) * 60),
    fim: paraHora(Math.min(24 * 60, Math.ceil(fim / 60) * 60)),
  }
}

function textoDaJornada(expediente: Faixa[], semExpediente: string): string {
  if (expediente.length === 0) return semExpediente
  return expediente.map((f) => `${f.inicio}–${f.fim}`).join(' · ')
}

/**
 * Uma coluna por barbeiro ativo da unidade, na ordem da API; depois, quem tem agendamento no dia
 * mas não está mais na unidade e, por último, "Sem barbeiro". Um cancelado só aparece se não
 * estiver sob outro agendamento (o horário foi reaproveitado).
 */
export function montarColunas(
  grade: Grade | undefined,
  agendamentos: Agendamento[],
  data: string,
  limites: Faixa,
  rotulos: { semBarbeiro: string; foraDaUnidade: string; semExpediente: string },
): ColunaMontada[] {
  const porBarbeiro = new Map<string, Agendamento[]>()
  for (const a of agendamentos) {
    const chave = a.barbeiroId == null ? SEM_BARBEIRO : String(a.barbeiroId)
    porBarbeiro.set(chave, [...(porBarbeiro.get(chave) ?? []), a])
  }
  const cartoes = (chave: string) => {
    const lista = (porBarbeiro.get(chave) ?? []).map((a) => paraCartao(a, data))
    const ativos = lista.filter((c) => c.status !== 'CANCELADO')
    return lista.filter((c) => c.status !== 'CANCELADO' || !ativos.some((x) => tocam(x, c)))
  }
  const coluna = (
    id: string,
    nome: string,
    expediente: Faixa[],
    bloqueios: ColunaDeBarbeiro['bloqueios'],
    jornada: string,
    /** Sem barbeiro não tem jornada: nada em cinza e nenhum horário livre. */
    semJornada = false,
  ): ColunaMontada => ({
    barbeiroId: id,
    nome,
    jornada,
    expediente,
    foraDaJornada: semJornada ? [] : subtrair([limites], expediente),
    bloqueios,
    agendamentos: cartoes(id),
  })

  const colunas = (grade?.barbeiros ?? []).map((b) => {
    const expediente = (b.expediente ?? []).map((f) => ({
      inicio: f.inicio ?? '',
      fim: f.fim ?? '',
    }))
    return coluna(
      String(b.id),
      b.nome ?? '',
      expediente,
      (b.bloqueios ?? []).map((x) => ({
        inicio: horaNoDia(x.inicio ?? '', data, 'inicio'),
        fim: horaNoDia(x.fim ?? '', data, 'fim'),
        motivo: x.motivo ?? '',
      })),
      textoDaJornada(expediente, rotulos.semExpediente),
    )
  })
  const naGrade = new Set(colunas.map((c) => c.barbeiroId))
  for (const [chave, lista] of porBarbeiro) {
    if (chave === SEM_BARBEIRO || naGrade.has(chave)) continue
    colunas.push(coluna(chave, lista[0]?.barbeiroNome ?? '', [], [], rotulos.foraDaUnidade))
  }
  if (porBarbeiro.has(SEM_BARBEIRO)) {
    colunas.push(coluna(SEM_BARBEIRO, rotulos.semBarbeiro, [], [], '', true))
  }
  return colunas
}
/**
 * Lista do dia no celular: agendamentos, bloqueios, fora da jornada e os intervalos livres do
 * expediente (de 15 min ou mais), por início, com a linha da hora atual. O livre só começa a partir
 * de `minimo` (a primeira hora que ainda dá para agendar; `24:00` em dia passado, sem livre).
 */
export function itensDaLista(
  coluna: ColunaMontada,
  agora: string | null,
  minimo: string | null = null,
): ItemDaListaDoDia[] {
  const ocupados: Faixa[] = [
    ...coluna.bloqueios,
    ...coluna.agendamentos.filter((a) => a.status !== 'CANCELADO'),
  ]
  const livres = subtrair(coluna.expediente, ocupados)
    .map((f) => (minimo && emMinutos(f.inicio) < emMinutos(minimo) ? { ...f, inicio: minimo } : f))
    .filter((f) => emMinutos(f.fim) - emMinutos(f.inicio) >= 15)
    .filter((f) => emMinutos(f.fim) - emMinutos(f.inicio) >= 15)

  const itens: { inicio: string; item: ItemDaListaDoDia }[] = [
    ...coluna.agendamentos.map((a) => ({
      inicio: a.inicio,
      item: { tipo: 'agendamento', agendamento: a } as const,
    })),
    ...coluna.bloqueios.map((b) => ({
      inicio: b.inicio,
      item: { tipo: 'bloqueio', bloqueio: b } as const,
    })),
    ...coluna.foraDaJornada.map((f) => ({
      inicio: f.inicio,
      item: { tipo: 'fora-da-jornada', faixa: f } as const,
    })),
    ...livres.map((f) => ({ inicio: f.inicio, item: { tipo: 'livre', faixa: f } as const })),
  ]
  itens.sort((a, b) => emMinutos(a.inicio) - emMinutos(b.inicio))
  const lista = itens.map((i) => i.item)
  if (agora) {
    const posicao = itens.findIndex((i) => emMinutos(i.inicio) > emMinutos(agora))
    lista.splice(posicao === -1 ? lista.length : posicao, 0, { tipo: 'agora', hora: agora })
  }
  return lista
}

/**
 * Primeira hora que dá para agendar na data (SPEC 4.1: 1 h de antecedência, grade de 15 min):
 * dia passado → `24:00` (nenhuma); hoje → agora + 1 h, arredondado para cima; futuro → sem mínimo.
 */
export function minimoParaAgendar(data: string, hoje: string, minutosAgora: number): string | null {
  if (data < hoje) return FIM_DO_DIA
  if (data > hoje) return null
  return paraHora(Math.min(24 * 60, Math.ceil((minutosAgora + 60) / 15) * 15))
}
