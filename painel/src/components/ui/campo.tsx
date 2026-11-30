// "Campo" do design.md: rótulo, controle, ajuda (quebra linha) e mensagem de erro.
import * as React from 'react'
import { Label } from '@/components/ui/label'
import { cn } from '@/lib/utils'

interface CampoProps {
  id: string
  rotulo: string
  ajuda?: string
  erro?: string
  className?: string
  children: React.ReactElement<{
    id?: string
    'aria-invalid'?: boolean
    'aria-describedby'?: string
  }>
}

function Campo({ id, rotulo, ajuda, erro, className, children }: CampoProps) {
  const descricoes = [ajuda ? `${id}-ajuda` : null, erro ? `${id}-erro` : null]
    .filter(Boolean)
    .join(' ')
  const controle = React.cloneElement(children, {
    id,
    'aria-invalid': erro ? true : undefined,
    'aria-describedby': descricoes || undefined,
  })
  return (
    <div className={cn('flex min-w-0 flex-col gap-2', className)}>
      <Label htmlFor={id}>{rotulo}</Label>
      {controle}
      {ajuda && (
        <p id={`${id}-ajuda`} className="text-xs text-muted-foreground">
          {ajuda}
        </p>
      )}
      {erro && (
        <p id={`${id}-erro`} role="alert" className="text-xs text-destructive">
          {erro}
        </p>
      )}
    </div>
  )
}

export { Campo }
