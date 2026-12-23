import { TelaInicial, useInicioVM } from '@/features/agendamento'

export default function Inicio() {
  return <TelaInicial vm={useInicioVM()} />
}
