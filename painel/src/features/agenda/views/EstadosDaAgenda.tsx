// Estados da Agenda (tela 09): vazio e carregando (esqueleto no formato da grade).
import { Calendar, Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { textos } from '../textos'

export function AgendaVazia({
  data,
  unidade,
  aoCriar,
}: {
  data: string
  unidade: string
  aoCriar?: () => void
}) {
  return (
    <div className="flex flex-col items-center gap-3 rounded-lg border border-border px-6 py-10 text-center">
      <span className="flex size-12 items-center justify-center rounded-full bg-muted">
        <Calendar className="size-5 text-muted-foreground" aria-hidden />
      </span>
      <p className="text-base font-semibold">{textos.vazio}</p>
      <p className="max-w-sm text-sm text-muted-foreground">{textos.vazioDetalhe(data, unidade)}</p>
      <Button onClick={aoCriar}>
        <Plus aria-hidden />
        {textos.novoAgendamento}
      </Button>
    </div>
  )
}

export function AgendaCarregando({ colunas = 3 }: { colunas?: number }) {
  const lista = Array.from({ length: colunas }, (_, i) => i)
  return (
    <div
      className="flex flex-col gap-3 rounded-lg border border-border p-6"
      aria-busy="true"
      aria-label={textos.carregando}
    >
      <p className="text-xs text-muted-foreground">{textos.carregando}</p>
      <div
        className="grid gap-3"
        style={{ gridTemplateColumns: `repeat(${colunas}, minmax(0, 1fr))` }}
      >
        {lista.map((i) => (
          <Skeleton key={`t${i}`} className="h-5" />
        ))}
        {lista.map((i) => (
          <Skeleton key={`a${i}`} className="h-14" />
        ))}
        {lista.map((i) => (
          <Skeleton key={`b${i}`} className="h-10" />
        ))}
        {lista.map((i) => (
          <Skeleton key={`c${i}`} className="h-18" />
        ))}
      </div>
    </div>
  )
}
