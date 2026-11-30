// "Seleção: caixa com seta" (design.md). Um <select> nativo com a aparência dos campos: funciona
// bem no celular, com teclado e leitores de tela, sem portal.
import * as React from 'react'
import { ChevronDown } from 'lucide-react'
import { cn } from '@/lib/utils'

function Selecao({ className, children, ...props }: React.ComponentProps<'select'>) {
  return (
    <div className={cn('relative w-full', className)}>
      <select
        data-slot="selecao"
        className={cn(
          'h-9 w-full cursor-pointer appearance-none rounded-md border border-input bg-background pr-9 pl-3 text-sm text-foreground outline-none disabled:cursor-not-allowed disabled:opacity-50',
          'focus-visible:border-ring focus-visible:ring-1 focus-visible:ring-ring',
          'aria-invalid:border-destructive',
        )}
        {...props}
      >
        {children}
      </select>
      <ChevronDown
        aria-hidden
        className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-muted-foreground"
      />
    </div>
  )
}

export { Selecao }
