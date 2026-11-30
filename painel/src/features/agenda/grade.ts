// Geometria da grade da agenda (painel-v1.md, design.md): 15 min = 24 px.
import type { Faixa } from './tipos'

export const PX_POR_15_MIN = 24
export const PX_POR_MINUTO = PX_POR_15_MIN / 15

export function emMinutos(hora: string): number {
  const [h, m] = hora.split(':').map(Number)
  return (h ?? 0) * 60 + (m ?? 0)
}

export function duracaoEmMinutos(faixa: Faixa): number {
  return emMinutos(faixa.fim) - emMinutos(faixa.inicio)
}

/** Posição vertical (px) de uma hora dentro da grade que começa em `inicioDaGrade`. */
export function topo(hora: string, inicioDaGrade: string): number {
  return (emMinutos(hora) - emMinutos(inicioDaGrade)) * PX_POR_MINUTO
}

export function altura(faixa: Faixa): number {
  return duracaoEmMinutos(faixa) * PX_POR_MINUTO
}

/**
 * O que cabe no cartão, pela duração (revisão da rodada 1):
 * - até 30 min: horário e cliente;
 * - 45 min: horário, cliente e etiquetas (sem etiqueta, os serviços);
 * - 60 min ou mais: horário, cliente, serviços e etiquetas.
 */
export function conteudoDoCartao(duracao: number, temEtiqueta: boolean) {
  if (duracao <= 30) return { servicos: false, etiquetas: false }
  if (duracao < 60) return { servicos: !temEtiqueta, etiquetas: temEtiqueta }
  return { servicos: true, etiquetas: temEtiqueta }
}

export function horasCheias(inicio: string, fim: string): string[] {
  const horas: string[] = []
  for (let m = Math.ceil(emMinutos(inicio) / 60) * 60; m <= emMinutos(fim); m += 60) {
    horas.push(`${String(m / 60).padStart(2, '0')}:00`)
  }
  return horas
}

export function paraHora(minutos: number): string {
  return `${String(Math.floor(minutos / 60)).padStart(2, '0')}:${String(minutos % 60).padStart(2, '0')}`
}
