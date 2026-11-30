// "Status" do design.md: sempre cor + texto (ponto, ✓, ✕ ou alerta), nunca só cor.
import { Check, TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import { coresDoStatus } from '../cores'
import type { StatusDoAgendamento as Status } from '../tipos'

export function MarcaDoStatus({ status, className }: { status: Status; className?: string }) {
  const classe = cn('size-3 shrink-0', className)
  switch (status) {
    case 'CONCLUIDO':
      return <Check className={classe} aria-hidden />
    case 'CANCELADO':
    case 'NAO_COMPARECEU':
      return <X className={classe} aria-hidden />
    case 'NAO_ATUALIZADO':
      return <TriangleAlert className={classe} aria-hidden />
    default:
      return <span className="size-1.5 shrink-0 rounded-full bg-current" aria-hidden />
  }
}

/** Selo de status (pílula): detalhe, tabelas e pendências. */
export function StatusDoAgendamento({ status }: { status: Status }) {
  const cores = coresDoStatus[status]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 text-xs font-medium whitespace-nowrap',
        cores.fundo,
        cores.borda,
        cores.texto,
      )}
    >
      <MarcaDoStatus status={status} />
      {textos.status[status]}
    </span>
  )
}
