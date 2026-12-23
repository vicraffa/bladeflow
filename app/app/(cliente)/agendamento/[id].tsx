import { TelaDoAgendamento, useDetalheVM } from '@/features/agendamento'

export default function Agendamento() {
  return <TelaDoAgendamento vm={useDetalheVM()} />
}
