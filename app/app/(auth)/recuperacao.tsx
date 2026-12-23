import { TelaDeRecuperacao, useRecuperacaoVM } from '@/features/conta'

export default function Recuperacao() {
  return <TelaDeRecuperacao vm={useRecuperacaoVM()} />
}
