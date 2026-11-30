// "Etiqueta" do design.md: Encaixe (Zap), Assinatura (CreditCard), Qualquer um (Shuffle).
import { CreditCard, Shuffle, Zap } from 'lucide-react'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import type { TipoDeEtiqueta } from '../tipos'

const estilos: Record<TipoDeEtiqueta, { classe: string; Icone: typeof Zap }> = {
  ENCAIXE: { classe: 'bg-primary-subtle text-primary', Icone: Zap },
  ASSINATURA: { classe: 'bg-status-concluido-bg text-status-concluido-texto', Icone: CreditCard },
  QUALQUER_UM: { classe: 'bg-muted text-muted-foreground', Icone: Shuffle },
}

export function Etiqueta({ tipo }: { tipo: TipoDeEtiqueta }) {
  const { classe, Icone } = estilos[tipo]
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1 rounded-sm px-1.5 py-0.5 text-xs font-medium whitespace-nowrap',
        classe,
      )}
    >
      <Icone className="size-3" aria-hidden />
      {textos.etiquetas[tipo]}
    </span>
  )
}
