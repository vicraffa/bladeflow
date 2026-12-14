// Conta (`/conta`, todos os perfis; P40) ligada aos ViewModels.
import { useContaVM, useTrocaDeSenhaVM } from '../viewmodels/conta'
import { DadosDaConta, SairDaConta, TrocaDeSenha } from '../views/Conta'

export function PaginaDaConta() {
  const conta = useContaVM()
  const troca = useTrocaDeSenhaVM()
  return (
    <div className="flex w-full max-w-2xl flex-col gap-4">
      <DadosDaConta vm={conta} />
      <TrocaDeSenha vm={troca} />
      <SairDaConta vm={conta} />
    </div>
  )
}
