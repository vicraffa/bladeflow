import type { Esquemas } from '@bladeflow/api-client'
import {
  dataCivilEmSaoPaulo,
  formatarDataPorExtenso,
  formatarDiaCurto,
  formatarDinheiro,
  formatarHora,
} from '@bladeflow/dominio'
import { textos } from '../textos'

type Agendamento = Esquemas['AgendamentoResposta']

/** Instante → `Quarta-feira, 23 de dezembro, 14:00`, em São Paulo. */
export function quandoPorExtenso(iso: string | undefined): string {
  return iso ? `${formatarDataPorExtenso(dataCivilEmSaoPaulo(iso))}, ${formatarHora(iso)}` : ''
}

/** Instante → `qua, 23/12, às 14:00`, para o meio de uma frase. */
export function quandoCurto(iso: string): string {
  return `${formatarDiaCurto(dataCivilEmSaoPaulo(iso))}, às ${formatarHora(iso)}`
}

/** A linha de resumo de um agendamento, usada no início e no histórico. */
export function cartaoDoAgendamento(a: Agendamento) {
  const t = textos.inicio
  return {
    id: a.id ?? 0,
    quando: quandoPorExtenso(a.inicio),
    servicos: (a.itens ?? []).map((i) => i.nome ?? '').join(' e '),
    ondeEComQuem: [a.unidadeNome, a.barbeiroNome ?? t.semBarbeiro].filter(Boolean).join(' · '),
    status: t.status[a.status ?? ''] ?? '',
    aguardando: a.status === 'NAO_ATUALIZADO',
    encerrado: a.status === 'CANCELADO' || a.status === 'NAO_COMPARECEU',
  }
}

/** Cada serviço com o preço, ou "Coberto pela assinatura". */
export function itensComValor(a: Agendamento) {
  return (a.itens ?? []).map((i, indice) => ({
    id: `${i.servicoId ?? indice}`,
    nome: i.nome ?? '',
    valor: i.coberto ? textos.agendar.resumo.coberto : i.preco ? formatarDinheiro(i.preco) : '',
  }))
}
