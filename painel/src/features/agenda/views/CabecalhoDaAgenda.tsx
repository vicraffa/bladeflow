// Cabeçalho da agenda no desktop: visão (Dia, Semana, Mês), navegação entre períodos, título,
// resumo e os botões "Encaixe" e "Novo agendamento" (painel-v1.md). A unidade fica no seletor do
// layout.
import { ChevronLeft, ChevronRight, Plus, Zap } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import type { Visao } from '../model/periodo'
import { textos } from '../textos'

const VISOES: Visao[] = ['dia', 'semana', 'mes']

/** Seletor Dia | Semana | Mês. */
export function SeletorDeVisao({
  visao,
  aoMudar,
  className,
}: {
  visao: Visao
  aoMudar: (visao: Visao) => void
  className?: string
}) {
  return (
    <div
      role="group"
      aria-label={textos.visao}
      className={cn('inline-flex rounded-md border border-border p-0.5', className)}
    >
      {VISOES.map((v) => (
        <button
          key={v}
          type="button"
          aria-pressed={v === visao}
          onClick={() => aoMudar(v)}
          className={cn(
            'h-8 flex-1 cursor-pointer rounded-[6px] px-3 text-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
            v === visao
              ? 'bg-foreground font-medium text-background'
              : 'text-muted-foreground hover:text-foreground',
          )}
        >
          {textos.visoes[v]}
        </button>
      ))}
    </div>
  )
}

interface CabecalhoProps {
  visao: Visao
  aoMudarVisao: (visao: Visao) => void
  titulo: string
  resumo: string
  unidade: string
  /** O período já contém hoje: "Hoje" fica desligado. */
  ehHoje: boolean
  aoAnterior: () => void
  aoProximo: () => void
  aoHoje: () => void
  aoEncaixe: () => void
  aoNovo: () => void
}

export function CabecalhoDaAgenda(p: CabecalhoProps) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="flex items-center gap-3">
        <div className="flex items-center gap-1">
          <Button
            variant="outline"
            size="icon"
            aria-label={textos.anterior[p.visao]}
            onClick={p.aoAnterior}
          >
            <ChevronLeft aria-hidden />
          </Button>
          <Button
            variant="outline"
            size="icon"
            aria-label={textos.proximo[p.visao]}
            onClick={p.aoProximo}
          >
            <ChevronRight aria-hidden />
          </Button>
        </div>
        <Button variant="outline" onClick={p.aoHoje} disabled={p.ehHoje}>
          {textos.hoje}
        </Button>
        <div className="flex flex-col">
          <h2 className="text-lg font-semibold">{p.titulo}</h2>
          <span className="text-xs text-muted-foreground">
            {p.resumo} · {p.unidade}
          </span>
        </div>
      </div>
      <div className="flex items-center gap-2">
        <SeletorDeVisao visao={p.visao} aoMudar={p.aoMudarVisao} />
        <Button variant="outline" onClick={p.aoEncaixe}>
          <Zap aria-hidden />
          {textos.encaixe}
        </Button>
        <Button onClick={p.aoNovo}>
          <Plus aria-hidden />
          {textos.novoAgendamento}
        </Button>
      </div>
    </div>
  )
}
