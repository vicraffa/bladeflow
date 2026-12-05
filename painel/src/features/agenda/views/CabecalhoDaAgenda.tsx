// Cabeçalho da agenda no desktop: navegação entre dias, data por extenso, resumo e os botões
// "Encaixe" e "Novo agendamento" (painel-v1.md). A unidade fica no seletor do layout.
import { ChevronLeft, ChevronRight, Plus, Zap } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { textos } from '../textos'

interface CabecalhoProps {
  titulo: string
  resumo: string
  unidade: string
  ehHoje: boolean
  aoDiaAnterior: () => void
  aoProximoDia: () => void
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
            aria-label={textos.diaAnterior}
            onClick={p.aoDiaAnterior}
          >
            <ChevronLeft aria-hidden />
          </Button>
          <Button
            variant="outline"
            size="icon"
            aria-label={textos.proximoDia}
            onClick={p.aoProximoDia}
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
