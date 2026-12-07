// Diálogo de registrar pagamento ligado ao ViewModel. Montado só enquanto aberto: cada abertura tem
// a sua chave de idempotência.
import { useRegistrarPagamentoVM } from '../viewmodels/useRegistrarPagamentoVM'
import { DialogoDeRegistrarPagamento } from './DialogoDeRegistrarPagamento'

export function RegistrarPagamento({
  agendamentoId,
  aoFechar,
}: {
  agendamentoId: number
  aoFechar: () => void
}) {
  const vm = useRegistrarPagamentoVM(agendamentoId, aoFechar)
  return <DialogoDeRegistrarPagamento {...vm} />
}
