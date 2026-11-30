import { Clock } from 'lucide-react'

export function EmBreve() {
  return (
    <div className="flex flex-col items-center gap-3 rounded-lg border border-border px-6 py-10 text-center">
      <span className="flex size-12 items-center justify-center rounded-full bg-muted">
        <Clock className="size-5 text-muted-foreground" aria-hidden />
      </span>
      <p className="text-base font-semibold">Em breve</p>
      <p className="max-w-sm text-sm text-muted-foreground">
        Esta tela entra numa próxima versão do painel.
      </p>
    </div>
  )
}
