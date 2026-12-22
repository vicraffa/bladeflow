// Peças de lista compartilhadas pelas telas do painel: barra com filtro e ação, carregando, vazia e paginação.
import { Plus } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Label } from '@/components/ui/label'
import { Skeleton } from '@/components/ui/skeleton'
import { textos } from '../textos'

export function BarraDaLista({
  filtro,
  filtroMarcado,
  aoFiltrar,
  acao,
  aoAgir,
}: {
  filtro: string
  filtroMarcado: boolean
  aoFiltrar: (marcado: boolean) => void
  acao: string
  aoAgir: () => void
}) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex items-center gap-2">
        <Checkbox
          id="filtro-inativos"
          checked={filtroMarcado}
          onCheckedChange={(v) => aoFiltrar(v === true)}
        />
        <Label htmlFor="filtro-inativos" className="font-normal">
          {filtro}
        </Label>
      </div>
      <Button onClick={aoAgir}>
        <Plus aria-hidden />
        {acao}
      </Button>
    </div>
  )
}

export function ListaCarregando() {
  return (
    <div className="flex flex-col gap-2" aria-busy="true" aria-label={textos.carregando}>
      <Skeleton className="h-10 w-full" />
      <Skeleton className="h-12 w-full" />
      <Skeleton className="h-12 w-full" />
    </div>
  )
}

export function ListaVazia({ texto }: { texto: string }) {
  return (
    <p className="rounded-md border border-border bg-sidebar px-4 py-8 text-center text-sm text-muted-foreground">
      {texto}
    </p>
  )
}

export function Paginacao({
  texto,
  aoAnterior,
  aoProxima,
}: {
  texto: string
  aoAnterior?: () => void
  aoProxima?: () => void
}) {
  return (
    <div className="flex items-center justify-end gap-3 text-sm text-muted-foreground">
      <span>{texto}</span>
      <Button variant="outline" size="sm" disabled={!aoAnterior} onClick={aoAnterior}>
        {textos.anterior}
      </Button>
      <Button variant="outline" size="sm" disabled={!aoProxima} onClick={aoProxima}>
        {textos.proxima}
      </Button>
    </div>
  )
}
