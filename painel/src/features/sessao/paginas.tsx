// Liga cada ViewModel à sua View (ADR-0020).
import { useLoginVM } from './viewmodels/useLoginVM'
import { useRecuperacaoDeSenhaVM } from './viewmodels/useRecuperacaoDeSenhaVM'
import { TelaDeLogin } from './views/TelaDeLogin'
import { TelaDeRecuperacao } from './views/TelaDeRecuperacao'

export function PaginaDeLogin() {
  return <TelaDeLogin {...useLoginVM()} />
}

export function PaginaDeRecuperacao() {
  return <TelaDeRecuperacao {...useRecuperacaoDeSenhaVM()} />
}
