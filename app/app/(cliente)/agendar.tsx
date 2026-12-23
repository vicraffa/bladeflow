import { TelaDeAgendar, useAgendarVM } from '@/features/agendamento'

export default function Agendar() {
  return <TelaDeAgendar vm={useAgendarVM()} />
}
