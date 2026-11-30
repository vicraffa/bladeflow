// Tipos de interface dos componentes da Agenda: o que a tela mostra. NÃO são tipos de resposta
// da API; a ligação com os tipos gerados entra no PR de cada rota da agenda (ADR-0020).

export type StatusDoAgendamento =
  'AGENDADO' | 'CONCLUIDO' | 'CANCELADO' | 'NAO_COMPARECEU' | 'NAO_ATUALIZADO' | 'SEM_BARBEIRO'

export type TipoDeEtiqueta = 'ENCAIXE' | 'ASSINATURA' | 'QUALQUER_UM'

/** Horas de parede em São Paulo, `HH:mm`. */
export interface Faixa {
  inicio: string
  fim: string
}

export interface AgendamentoNaAgenda extends Faixa {
  id: string
  cliente: string
  servicos: string
  status: StatusDoAgendamento
  etiquetas: TipoDeEtiqueta[]
}

export interface BloqueioNaAgenda extends Faixa {
  motivo: string
}

export interface ColunaDeBarbeiro {
  barbeiroId: string
  nome: string
  jornada: string
  foraDaJornada: Faixa[]
  bloqueios: BloqueioNaAgenda[]
  agendamentos: AgendamentoNaAgenda[]
}

export type ItemDaListaDoDia =
  | { tipo: 'agendamento'; agendamento: AgendamentoNaAgenda }
  | { tipo: 'livre'; faixa: Faixa }
  | { tipo: 'fora-da-jornada'; faixa: Faixa }
  | { tipo: 'bloqueio'; bloqueio: BloqueioNaAgenda }
  | { tipo: 'agora'; hora: string }
