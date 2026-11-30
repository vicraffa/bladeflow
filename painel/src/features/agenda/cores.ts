// Classes de cor de cada status (tokens --status-* do design.md).
import type { StatusDoAgendamento as Status } from './tipos'

export const coresDoStatus: Record<Status, { fundo: string; borda: string; texto: string }> = {
  AGENDADO: {
    fundo: 'bg-status-agendado-bg',
    borda: 'border-status-agendado-borda',
    texto: 'text-status-agendado-texto',
  },
  CONCLUIDO: {
    fundo: 'bg-status-concluido-bg',
    borda: 'border-status-concluido-borda',
    texto: 'text-status-concluido-texto',
  },
  CANCELADO: {
    fundo: 'bg-status-cancelado-bg',
    borda: 'border-status-cancelado-borda',
    texto: 'text-status-cancelado-texto',
  },
  NAO_COMPARECEU: {
    fundo: 'bg-status-nao-compareceu-bg',
    borda: 'border-status-nao-compareceu-borda',
    texto: 'text-status-nao-compareceu-texto',
  },
  NAO_ATUALIZADO: {
    fundo: 'bg-status-nao-atualizado-bg',
    borda: 'border-status-nao-atualizado-borda',
    texto: 'text-status-nao-atualizado-texto',
  },
  SEM_BARBEIRO: {
    fundo: 'bg-status-sem-barbeiro-bg',
    borda: 'border-status-sem-barbeiro-borda',
    texto: 'text-status-sem-barbeiro-texto',
  },
}
