// Minha agenda (`/minha-agenda`, só BARBEIRO) ligada aos ViewModels.
import { useMeuDetalheVM, useMinhaAgendaVM } from '../viewmodels/useMinhaAgendaVM'
import { MeuDetalhe, MinhaAgenda } from '../views/MinhaAgenda'

function DetalheConectado({ id, aoFechar }: { id: number; aoFechar: () => void }) {
  return <MeuDetalhe vm={useMeuDetalheVM(id)} aoFechar={aoFechar} />
}

export function PaginaDaMinhaAgenda() {
  const vm = useMinhaAgendaVM()
  return (
    <>
      <MinhaAgenda vm={vm} />
      {vm.agendamentoAberto != null && (
        <DetalheConectado
          key={vm.agendamentoAberto}
          id={vm.agendamentoAberto}
          aoFechar={vm.fechar}
        />
      )}
    </>
  )
}
