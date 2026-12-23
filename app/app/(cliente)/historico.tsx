import { TelaDeHistorico, useHistoricoVM } from '@/features/agendamento'

export default function Historico() {
  return <TelaDeHistorico vm={useHistoricoVM()} />
}
