import { TelaDeCadastro, useCadastroVM } from '@/features/conta'

export default function Cadastro() {
  return <TelaDeCadastro vm={useCadastroVM()} />
}
