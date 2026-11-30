// "Cartão de agendamento" do design.md: borda esquerda de 3 px e fundo do status; na grade, a
// altura é a duração (15 min = 24 px) e o conteúdo segue a regra por altura do painel-v1.md.
import { cn } from '@/lib/utils'
import { coresDoStatus } from '../cores'
import { altura, conteudoDoCartao, duracaoEmMinutos } from '../grade'
import { textos } from '../textos'
import type { AgendamentoNaAgenda } from '../tipos'
import { Etiqueta } from './Etiqueta'
import { MarcaDoStatus } from './StatusDoAgendamento'

interface CartaoProps {
  agendamento: AgendamentoNaAgenda
  /** `grade`: altura pela duração; `lista`: celular, tudo visível. */
  modo?: 'grade' | 'lista'
  aoAbrir?: (id: string) => void
}

export function CartaoDeAgendamento({ agendamento: a, modo = 'grade', aoAbrir }: CartaoProps) {
  const cores = coresDoStatus[a.status]
  const duracao = duracaoEmMinutos(a)
  const temEtiqueta = a.etiquetas.length > 0
  const mostra =
    modo === 'lista'
      ? { servicos: true, etiquetas: temEtiqueta }
      : conteudoDoCartao(duracao, temEtiqueta)
  const curto = modo === 'grade' && duracao <= 15
  const statusEmTexto = a.status !== 'AGENDADO'
  const horario = `${a.inicio}–${a.fim}`

  return (
    <button
      type="button"
      onClick={() => aoAbrir?.(a.id)}
      data-status={a.status}
      aria-label={`${horario}, ${a.cliente}, ${textos.status[a.status]}`}
      style={modo === 'grade' ? { height: altura(a) - 2 } : undefined}
      className={cn(
        'flex w-full cursor-pointer flex-col overflow-hidden rounded-sm border-l-3 text-left focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
        cores.fundo,
        cores.borda,
        curto ? 'justify-center px-3' : 'gap-0.5 px-3 py-1.5',
      )}
    >
      <span
        className={cn('flex items-center justify-between gap-2 text-xs font-medium', cores.texto)}
      >
        <span className="truncate">
          {horario}
          {curto && <span className="text-foreground"> · {a.cliente}</span>}
        </span>
        {statusEmTexto && (
          <span className="flex shrink-0 items-center gap-1">
            <MarcaDoStatus status={a.status} />
            {textos.status[a.status]}
          </span>
        )}
      </span>
      {!curto && (
        <span
          className={cn(
            'truncate text-sm font-semibold',
            a.status === 'CANCELADO' ? 'text-muted-foreground line-through' : 'text-foreground',
          )}
        >
          {a.cliente}
        </span>
      )}
      {mostra.servicos && a.servicos && (
        <span className="truncate text-xs text-muted-foreground">{a.servicos}</span>
      )}
      {mostra.etiquetas && (
        <span className="flex flex-wrap gap-1 pt-0.5">
          {a.etiquetas.map((e) => (
            <Etiqueta key={e} tipo={e} />
          ))}
        </span>
      )}
    </button>
  )
}
