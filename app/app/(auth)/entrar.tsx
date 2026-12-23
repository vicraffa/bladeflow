import { TelaDeEntrada, useEntrarVM } from '@/features/conta'

export default function Entrar() {
  return <TelaDeEntrada vm={useEntrarVM()} />
}
