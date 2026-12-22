// Etiqueta Ativo/Inativo (com as cores dos status Concluído e Cancelado).
import { cn } from '@/lib/utils'
import { textos } from '../textos'

export function Situacao({ ativo, feminino = false }: { ativo: boolean; feminino?: boolean }) {
  const texto = ativo
    ? feminino
      ? textos.ativa
      : textos.ativo
    : feminino
      ? textos.inativa
      : textos.inativo
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 text-xs font-medium',
        ativo
          ? 'border-status-concluido-borda bg-status-concluido-bg text-status-concluido-texto'
          : 'border-status-cancelado-borda bg-status-cancelado-bg text-status-cancelado-texto',
      )}
    >
      {texto}
    </span>
  )
}
