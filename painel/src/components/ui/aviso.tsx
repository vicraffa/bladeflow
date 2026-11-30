// "Aviso" do design.md: atenção (cores do status Não atualizado, ícone de alerta) ou informação
// (--muted, --border, --muted-foreground, ícone de informação).
import * as React from 'react'
import { Info, TriangleAlert } from 'lucide-react'
import { cn } from '@/lib/utils'

interface AvisoProps {
  tipo?: 'atencao' | 'informacao'
  titulo?: string
  children?: React.ReactNode
  className?: string
}

function Aviso({ tipo = 'informacao', titulo, children, className }: AvisoProps) {
  const Icone = tipo === 'atencao' ? TriangleAlert : Info
  return (
    <div
      role={tipo === 'atencao' ? 'alert' : 'status'}
      className={cn(
        'flex gap-3 rounded-md border p-3 text-sm',
        tipo === 'atencao'
          ? 'border-status-nao-atualizado-borda bg-status-nao-atualizado-bg text-status-nao-atualizado-texto'
          : 'border-border bg-muted text-muted-foreground',
        className,
      )}
    >
      <Icone className="mt-0.5 size-4 shrink-0" aria-hidden />
      <div className="flex min-w-0 flex-col gap-1">
        {titulo && <p className="font-medium">{titulo}</p>}
        {children && <div className="text-xs">{children}</div>}
      </div>
    </div>
  )
}

export { Aviso }
