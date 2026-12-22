// Seção com título e ajuda opcional, usada por telas de lista e de detalhe.
import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function Secao({
  titulo,
  ajuda,
  children,
  className,
}: {
  titulo: string
  ajuda?: string
  children: ReactNode
  className?: string
}) {
  return (
    <section className={cn('flex flex-col gap-4', className)} aria-label={titulo}>
      <div className="flex flex-col gap-1">
        <h2 className="text-base font-semibold">{titulo}</h2>
        {ajuda && <p className="text-xs text-muted-foreground">{ajuda}</p>}
      </div>
      {children}
    </section>
  )
}
