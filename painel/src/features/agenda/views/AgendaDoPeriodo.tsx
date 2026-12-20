// Visões Semana e Mês (painel-v1.md): contagem de agendamentos não cancelados por dia e barbeiro;
// um clique abre o Dia. Desktop: tabela da semana e calendário do mês. Celular: lista dos 7 dias e
// calendário compacto só com totais.
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { cn } from '@/lib/utils'
import type { LinhaDoPeriodo } from '../model/periodo'
import { textos } from '../textos'
import { NOMES_DOS_DIAS } from '../viewmodels/useAgendaDoPeriodoVM'
import type { AgendaDoPeriodoVM, DiaDoMes } from '../viewmodels/useAgendaDoPeriodoVM'

const t = textos.periodo
const foco =
  'cursor-pointer focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none'

function Quantidade({ n, forte = false }: { n: number; forte?: boolean }) {
  return n > 0 ? (
    <span className={cn('tabular-nums', forte && 'font-semibold')}>{n}</span>
  ) : (
    <span className="text-muted-foreground">{t.nenhum}</span>
  )
}

/** Semana no desktop: barbeiros × dias, com total por dia e por barbeiro. */
export function SemanaDaAgenda({ vm }: { vm: AgendaDoPeriodoVM }) {
  const celula = (l: LinhaDoPeriodo, dia: (typeof vm.semana)[number]) => {
    const n = l.porDia[dia.data] ?? 0
    return (
      <TableCell
        key={dia.data}
        className={cn('p-0 text-center', dia.ehHoje && 'bg-primary-subtle')}
      >
        <button
          type="button"
          onClick={() => vm.abrirDia(dia.data, l.barbeiroId)}
          aria-label={t.abrirDoBarbeiro(l.nome, dia.porExtenso, t.agendamentos(n))}
          className={cn('h-11 w-full hover:bg-accent', foco)}
        >
          <Quantidade n={n} />
        </button>
      </TableCell>
    )
  }
  return (
    <div className="flex flex-col gap-2">
      <Table className="table-fixed">
        <TableHeader>
          <TableRow>
            <TableHead className="w-44">{t.barbeiro}</TableHead>
            {vm.semana.map((dia) => (
              <TableHead
                key={dia.data}
                className={cn('p-0 text-center', dia.ehHoje && 'bg-primary-subtle')}
              >
                <button
                  type="button"
                  onClick={() => vm.abrirDia(dia.data)}
                  aria-label={t.abrirDia(dia.porExtenso, t.agendamentos(dia.total))}
                  aria-current={dia.ehHoje ? 'date' : undefined}
                  className={cn(
                    'h-10 w-full hover:text-foreground',
                    dia.ehHoje && 'font-semibold text-primary',
                    foco,
                  )}
                >
                  {dia.rotulo}
                </button>
              </TableHead>
            ))}
            <TableHead className="w-20 text-center">{t.total}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {vm.linhas.map((l) => (
            <TableRow key={l.barbeiroId}>
              <TableCell className="truncate font-medium">{l.nome}</TableCell>
              {vm.semana.map((dia) => celula(l, dia))}
              <TableCell className="text-center">
                <Quantidade n={l.total} forte />
              </TableCell>
            </TableRow>
          ))}
          <TableRow className="bg-sidebar">
            <TableCell className="text-xs font-medium text-muted-foreground">{t.total}</TableCell>
            {vm.semana.map((dia) => (
              <TableCell
                key={dia.data}
                className={cn('text-center', dia.ehHoje && 'bg-primary-subtle')}
              >
                <Quantidade n={dia.total} forte />
              </TableCell>
            ))}
            <TableCell className="text-center">
              <Quantidade n={vm.total} forte />
            </TableCell>
          </TableRow>
        </TableBody>
      </Table>
      <p className="text-xs text-muted-foreground">{t.legenda}</p>
    </div>
  )
}

function CabecalhoDosDias({ curto = false }: { curto?: boolean }) {
  return (
    <div className="grid grid-cols-7 border-b border-border bg-sidebar" aria-hidden>
      {NOMES_DOS_DIAS.map((nome) => (
        <span
          key={nome}
          className="px-2 py-2 text-center text-xs font-medium text-muted-foreground"
        >
          {curto ? nome.charAt(0) : nome}
        </span>
      ))}
    </div>
  )
}

function NumeroDoDia({ dia }: { dia: DiaDoMes }) {
  return (
    <span
      className={cn(
        'flex size-6 items-center justify-center rounded-full text-xs tabular-nums',
        dia.ehHoje ? 'bg-primary font-semibold text-primary-foreground' : 'text-muted-foreground',
      )}
    >
      {dia.numero}
    </span>
  )
}

/** Mês no desktop: calendário com o total e até 3 barbeiros por dia. */
export function MesDaAgenda({ vm }: { vm: AgendaDoPeriodoVM }) {
  return (
    <div className="flex flex-col gap-2">
      <div className="overflow-hidden rounded-md border border-border">
        <CabecalhoDosDias />
        {vm.mes.map((semana, i) => (
          <div key={i} className="grid grid-cols-7 border-b border-border last:border-0">
            {semana.map((dia, j) =>
              dia ? (
                <button
                  key={dia.data}
                  type="button"
                  onClick={() => vm.abrirDia(dia.data)}
                  aria-label={t.abrirDia(dia.porExtenso, dia.resumo)}
                  aria-current={dia.ehHoje ? 'date' : undefined}
                  className={cn(
                    'flex min-h-28 flex-col gap-1 border-r border-border p-2 text-left last:border-r-0 hover:bg-accent',
                    dia.ehHoje && 'bg-primary-subtle',
                    foco,
                  )}
                >
                  <span className="flex items-center justify-between">
                    <NumeroDoDia dia={dia} />
                    {dia.total > 0 && (
                      <span className="text-sm font-semibold tabular-nums">{dia.total}</span>
                    )}
                  </span>
                  {dia.barbeiros.map((b) => (
                    <span key={b.nome} className="flex justify-between gap-2 text-xs">
                      <span className="truncate">{b.nome}</span>
                      <span className="tabular-nums text-muted-foreground">{b.quantidade}</span>
                    </span>
                  ))}
                  {dia.mais > 0 && (
                    <span className="text-xs text-muted-foreground">{t.mais(dia.mais)}</span>
                  )}
                </button>
              ) : (
                <span
                  key={`vazio-${j}`}
                  className="min-h-28 border-r border-border bg-sidebar last:border-r-0"
                />
              ),
            )}
          </div>
        ))}
      </div>
      <p className="text-xs text-muted-foreground">{t.legenda}</p>
    </div>
  )
}

/** Cabeçalho das visões no celular: setas, título e resumo. */
export function CabecalhoDoPeriodoNoCelular({ vm }: { vm: AgendaDoPeriodoVM }) {
  return (
    <div className="flex items-center justify-between gap-2">
      <Button
        variant="outline"
        size="icon"
        aria-label={textos.anterior[vm.visao]}
        onClick={vm.anterior}
      >
        <ChevronLeft aria-hidden />
      </Button>
      <div className="flex min-w-0 flex-col items-center text-center">
        <span className="text-base font-semibold">{vm.titulo}</span>
        <span className="text-xs text-muted-foreground">{vm.resumo}</span>
      </div>
      <Button
        variant="outline"
        size="icon"
        aria-label={textos.proximo[vm.visao]}
        onClick={vm.proximo}
      >
        <ChevronRight aria-hidden />
      </Button>
    </div>
  )
}

/** Semana no celular: os 7 dias em lista, com o total e os barbeiros do dia. */
export function SemanaNoCelular({ vm }: { vm: AgendaDoPeriodoVM }) {
  return (
    <ul className="flex flex-col gap-2">
      {vm.semana.map((dia) => (
        <li key={dia.data}>
          <button
            type="button"
            onClick={() => vm.abrirDia(dia.data)}
            aria-label={t.abrirDia(dia.porExtenso, t.agendamentos(dia.total))}
            aria-current={dia.ehHoje ? 'date' : undefined}
            className={cn(
              'flex w-full flex-col gap-1 rounded-lg border border-border px-4 py-3 text-left',
              dia.ehHoje && 'border-primary bg-primary-subtle',
              foco,
            )}
          >
            <span className="flex items-center justify-between gap-2">
              <span className={cn('text-sm font-medium', dia.ehHoje && 'text-primary')}>
                {dia.porExtenso}
              </span>
              <span className="text-sm">
                <Quantidade n={dia.total} forte />
              </span>
            </span>
            {dia.barbeiros.length > 0 && (
              <span className="text-xs text-muted-foreground">
                {dia.barbeiros.map((b) => `${b.nome} ${b.quantidade}`).join(' · ')}
              </span>
            )}
          </button>
        </li>
      ))}
    </ul>
  )
}

/** Mês no celular: calendário compacto, só com o total do dia. */
export function MesNoCelular({ vm }: { vm: AgendaDoPeriodoVM }) {
  return (
    <div className="overflow-hidden rounded-md border border-border">
      <CabecalhoDosDias curto />
      {vm.mes.map((semana, i) => (
        <div key={i} className="grid grid-cols-7 border-b border-border last:border-0">
          {semana.map((dia, j) =>
            dia ? (
              <button
                key={dia.data}
                type="button"
                onClick={() => vm.abrirDia(dia.data)}
                aria-label={t.abrirDia(dia.porExtenso, dia.resumo)}
                aria-current={dia.ehHoje ? 'date' : undefined}
                className={cn(
                  'flex h-14 flex-col items-center justify-center gap-0.5',
                  dia.ehHoje && 'bg-primary-subtle',
                  foco,
                )}
              >
                <NumeroDoDia dia={dia} />
                <span className="text-xs font-semibold tabular-nums">
                  {dia.total > 0 ? dia.total : ''}
                </span>
              </button>
            ) : (
              <span key={`vazio-${j}`} className="h-14 bg-sidebar" />
            ),
          )}
        </div>
      ))}
    </div>
  )
}
