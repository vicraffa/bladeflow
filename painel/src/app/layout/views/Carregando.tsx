import { Skeleton } from '@/components/ui/skeleton'

/** Esqueleto do painel enquanto a sessão carrega; sem girador de tela cheia (painel-v1.md). */
export function CarregandoPainel() {
  return (
    <div className="flex min-h-dvh" aria-busy="true" aria-label="Carregando">
      <div className="hidden w-64 flex-col gap-3 border-r border-border bg-sidebar p-4 lg:flex">
        <Skeleton className="h-7 w-32" />
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-9 w-full" />
        <Skeleton className="h-9 w-full" />
      </div>
      <div className="flex flex-1 flex-col gap-4 p-6">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-40 w-full" />
      </div>
    </div>
  )
}
