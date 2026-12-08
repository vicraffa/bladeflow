// Agenda no celular (tela 03): um barbeiro por vez (chips), lista do dia com a linha da hora
// atual, intervalos livres, fora da jornada e o botão flutuante "Novo". Na Minha agenda do barbeiro
// (só leitura) vai sem chips, sem "Agendar" e sem botões flutuantes.
import { ChevronLeft, ChevronRight, Clock, Plus, Zap } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import type { ItemDaListaDoDia } from '../tipos'
import { CartaoDeAgendamento } from './CartaoDeAgendamento'

interface ListaDoDiaProps {
  data: string
  resumo: string
  barbeiros: { id: string; nome: string }[]
  barbeiroSelecionado: string
  aoEscolherBarbeiro: (id: string) => void
  itens: ItemDaListaDoDia[]
  aoDiaAnterior?: () => void
  aoProximoDia?: () => void
  aoAbrir?: (id: string) => void
  aoAgendar?: (inicio: string) => void
  aoNovo?: () => void
  aoEncaixe?: () => void
}

export function ListaDoDia(props: ListaDoDiaProps) {
  return (
    <div className="relative flex flex-col gap-4 pb-20">
      <div className="flex items-center justify-between gap-2">
        <Button
          variant="outline"
          size="icon"
          aria-label="Dia anterior"
          onClick={props.aoDiaAnterior}
        >
          <ChevronLeft aria-hidden />
        </Button>
        <div className="flex min-w-0 flex-col items-center text-center">
          <span className="text-base font-semibold">{props.data}</span>
          <span className="text-xs text-muted-foreground">{props.resumo}</span>
        </div>
        <Button variant="outline" size="icon" aria-label="Próximo dia" onClick={props.aoProximoDia}>
          <ChevronRight aria-hidden />
        </Button>
      </div>

      {props.barbeiros.length > 0 && (
        <div role="tablist" aria-label={textos.barbeiros} className="flex gap-2 overflow-x-auto">
          {props.barbeiros.map((b) => {
            const ativo = b.id === props.barbeiroSelecionado
            return (
              <button
                key={b.id}
                type="button"
                role="tab"
                aria-selected={ativo}
                onClick={() => props.aoEscolherBarbeiro(b.id)}
                className={cn(
                  'h-9 shrink-0 cursor-pointer rounded-full border px-4 text-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                  ativo
                    ? 'border-foreground bg-foreground text-background'
                    : 'border-border text-muted-foreground',
                )}
              >
                {b.nome}
              </button>
            )
          })}
        </div>
      )}

      <ul className="flex flex-col gap-2">
        {props.itens.map((item, i) => {
          switch (item.tipo) {
            case 'agendamento':
              return (
                <li key={item.agendamento.id}>
                  <CartaoDeAgendamento
                    agendamento={item.agendamento}
                    modo="lista"
                    aoAbrir={props.aoAbrir}
                  />
                </li>
              )
            case 'agora':
              return (
                <li
                  key={`agora-${i}`}
                  data-testid="linha-agora"
                  className="flex items-center gap-2 text-xs font-medium text-agenda-agora"
                >
                  {item.hora}
                  <span className="h-0.5 flex-1 bg-agenda-agora" />
                </li>
              )
            case 'livre':
              return (
                <li
                  key={`livre-${item.faixa.inicio}`}
                  className="flex items-center justify-between gap-2 rounded-md border border-dashed border-input px-3 py-2.5 text-sm text-muted-foreground"
                >
                  <span className="flex items-center gap-2">
                    <Clock className="size-4" aria-hidden />
                    {textos.livre} · {item.faixa.inicio}–{item.faixa.fim}
                  </span>
                  {props.aoAgendar && (
                    <Button
                      variant="link"
                      size="sm"
                      onClick={() => props.aoAgendar?.(item.faixa.inicio)}
                    >
                      {textos.agendar}
                    </Button>
                  )}
                </li>
              )
            case 'fora-da-jornada':
              return (
                <li
                  key={`fora-${item.faixa.inicio}`}
                  className="rounded-md bg-agenda-fora-jornada px-3 py-2.5 text-xs text-muted-foreground"
                >
                  {item.faixa.inicio}–{item.faixa.fim} · {textos.foraDaJornada}
                </li>
              )
            case 'bloqueio':
              return (
                <li
                  key={`bloqueio-${item.bloqueio.inicio}`}
                  className="rounded-md border border-dashed border-input bg-agenda-bloqueio px-3 py-2.5 text-xs text-muted-foreground"
                >
                  {item.bloqueio.inicio}–{item.bloqueio.fim} ·{' '}
                  {textos.bloqueado(item.bloqueio.motivo)}
                </li>
              )
          }
        })}
      </ul>

      <div className="fixed right-4 bottom-4 flex gap-2">
        {props.aoEncaixe && (
          <Button
            variant="outline"
            className="h-11 rounded-lg bg-background shadow-flutuante"
            onClick={props.aoEncaixe}
          >
            <Zap aria-hidden />
            {textos.encaixe}
          </Button>
        )}
        {props.aoNovo && (
          <Button className="h-11 rounded-lg shadow-flutuante" onClick={props.aoNovo}>
            <Plus aria-hidden />
            {textos.novo}
          </Button>
        )}
      </div>
    </div>
  )
}
