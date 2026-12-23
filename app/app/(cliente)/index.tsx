import { TelaInicial, useInicioVM } from '@/features/conta'

export default function Inicio() {
  return <TelaInicial vm={useInicioVM()} />
}
