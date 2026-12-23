// Grade do dia (tela 02): uma coluna por barbeiro, 15 min = 24 px, coluna de horas de 56 px,
// fora da jornada em cinza claro, bloqueio com borda tracejada e motivo, linha da hora atual.
import { iniciais } from '@/lib/iniciais'
import { altura, horasCheias, topo } from '../grade'
import { textos } from '../textos'
import type { ColunaDeBarbeiro } from '../tipos'
import { CartaoDeAgendamento } from './CartaoDeAgendamento'

interface GradeProps {
  colunas: ColunaDeBarbeiro[]
  inicio: string
  fim: string
  /** Hora atual (`HH:mm`, São Paulo) quando o dia mostrado é hoje. */
  agora?: string | null
  aoAbrir?: (id: string) => void
}

export function GradeDaAgenda({ colunas, inicio, fim, agora, aoAbrir }: GradeProps) {
  const alturaTotal = altura({ inicio, fim })
  const horas = horasCheias(inicio, fim)
  const mostraAgora = agora != null && agora >= inicio && agora <= fim
  return (
    <div className="min-h-0 flex-1 overflow-auto" role="region" aria-label={textos.barbeiros}>
      <div className="min-w-max">
        <div className="sticky top-0 z-10 flex border-b border-border bg-background">
          <div className="w-14 shrink-0" />
          {colunas.map((c) => (
            <div key={c.barbeiroId} className="flex min-w-56 flex-1 items-center gap-3 px-2 py-3">
              <span
                aria-hidden
                className="flex size-8 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-medium"
              >
                {iniciais(c.nome)}
              </span>
              <span className="flex min-w-0 flex-col">
                <span className="truncate text-sm font-semibold">{c.nome}</span>
                <span className="truncate text-xs text-muted-foreground">
                  {textos.jornada(c.jornada)}
                </span>
              </span>
            </div>
          ))}
        </div>
        <div className="relative flex pt-2">
          <div className="relative w-14 shrink-0" style={{ height: alturaTotal }}>
            {horas.map((h) => (
              <span
                key={h}
                className="absolute right-3 -translate-y-1/2 text-xs text-muted-foreground"
                style={{ top: topo(h, inicio) }}
              >
                {h}
              </span>
            ))}
            {mostraAgora && agora && (
              <span
                className="absolute right-3 -translate-y-1/2 bg-background text-xs font-medium text-agenda-agora"
                style={{ top: topo(agora, inicio) }}
              >
                {agora}
              </span>
            )}
          </div>
          {colunas.map((c) => (
            <div
              key={c.barbeiroId}
              data-testid={`coluna-${c.barbeiroId}`}
              className="relative min-w-56 flex-1 border-l border-border"
              style={{ height: alturaTotal }}
            >
              {horas.map((h) => (
                <div
                  key={h}
                  aria-hidden
                  className="absolute inset-x-0 border-t border-border"
                  style={{ top: topo(h, inicio) }}
                />
              ))}
              {c.foraDaJornada.map((f) => (
                <div
                  key={`fora-${f.inicio}`}
                  data-testid="fora-da-jornada"
                  title={textos.foraDaJornada}
                  className="absolute inset-x-0 bg-agenda-fora-jornada"
                  style={{ top: topo(f.inicio, inicio), height: altura(f) }}
                />
              ))}
              {c.bloqueios.map((b) => (
                <div
                  key={`bloqueio-${b.inicio}`}
                  data-testid="bloqueio"
                  className="absolute inset-x-1 rounded-sm border border-dashed border-input bg-agenda-bloqueio px-3 py-2 text-xs text-muted-foreground"
                  style={{ top: topo(b.inicio, inicio) + 1, height: altura(b) - 2 }}
                >
                  {textos.bloqueado(b.motivo)}
                </div>
              ))}
              {c.agendamentos.map((a) => (
                <div
                  key={a.id}
                  className="absolute inset-x-1"
                  style={{ top: topo(a.inicio, inicio) + 1 }}
                >
                  <CartaoDeAgendamento agendamento={a} aoAbrir={aoAbrir} />
                </div>
              ))}
            </div>
          ))}
          {mostraAgora && agora && (
            <div
              data-testid="linha-agora"
              aria-label={`${textos.agora}: ${agora}`}
              className="pointer-events-none absolute right-0 left-14 h-0.5 bg-agenda-agora"
              style={{ top: topo(agora, inicio) + 8 - 1 }}
            >
              <span className="absolute -top-1 -left-1 size-2.5 rounded-full bg-agenda-agora" />
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
