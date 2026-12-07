// Assinaturas (rodada 3), só apresentação: abas, tabela no desktop e cartões no celular. Os
// botões só aparecem para o ADMIN.
import { Link } from 'react-router'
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
import { textos } from '../textos'
import type { linhaDaAssinatura } from '../viewmodels/useAssinaturasVM'

export type LinhaDaAssinatura = ReturnType<typeof linhaDaAssinatura>

export function AbasDeAssinaturas({
  abas,
  ativa,
  aoEscolher,
}: {
  abas: { id: string; rotulo: string }[]
  ativa: string
  aoEscolher: (id: string) => void
}) {
  return (
    <div role="tablist" className="flex gap-6 overflow-x-auto border-b border-border">
      {abas.map((a) => (
        <button
          key={a.id}
          type="button"
          role="tab"
          aria-selected={a.id === ativa}
          onClick={() => aoEscolher(a.id)}
          className={cn(
            '-mb-px border-b-2 py-2.5 text-sm font-medium whitespace-nowrap',
            a.id === ativa
              ? 'border-primary text-foreground'
              : 'border-transparent text-muted-foreground',
          )}
        >
          {a.rotulo}
        </button>
      ))}
    </div>
  )
}

export function AcoesDaLinha({
  l,
  aoRenovar,
  aoCancelar,
  aoDesfazer,
  desfazendo,
  className,
}: {
  l: Pick<LinhaDaAssinatura, 'id' | 'renovar' | 'motivoSemRenovar' | 'cancelar' | 'desfazer'>
  aoRenovar: (id: string) => void
  aoCancelar: (id: string) => void
  aoDesfazer: (id: string) => void
  desfazendo?: boolean
  className?: string
}) {
  return (
    <div className={cn('flex flex-wrap items-center gap-2', className)}>
      <Button
        variant="secondary"
        disabled={!l.renovar}
        title={l.motivoSemRenovar ?? undefined}
        onClick={() => aoRenovar(l.id)}
      >
        {textos.acoes.renovar}
      </Button>
      {l.cancelar && (
        <Button variant="outline-destructive" onClick={() => aoCancelar(l.id)}>
          {textos.acoes.cancelar}
        </Button>
      )}
      {l.desfazer && (
        <Button variant="outline" disabled={desfazendo} onClick={() => aoDesfazer(l.id)}>
          {textos.acoes.desfazer}
        </Button>
      )}
    </div>
  )
}

export function TabelaDeAssinaturas({
  linhas,
  comAcoes,
  aoRenovar,
  aoCancelar,
  aoDesfazer,
  desfazendo,
}: {
  linhas: LinhaDaAssinatura[]
  comAcoes: boolean
  aoRenovar: (id: string) => void
  aoCancelar: (id: string) => void
  aoDesfazer: (id: string) => void
  desfazendo?: boolean
}) {
  const acoes = (l: LinhaDaAssinatura, className?: string) =>
    comAcoes ? (
      <AcoesDaLinha
        l={l}
        aoRenovar={aoRenovar}
        aoCancelar={aoCancelar}
        aoDesfazer={aoDesfazer}
        desfazendo={desfazendo}
        className={className}
      />
    ) : null
  return (
    <>
      <div className="max-md:hidden">
        <Table>
          <TableHeader>
            <TableRow>
              {textos.colunas.map((c) => (
                <TableHead key={c}>{c}</TableHead>
              ))}
              {comAcoes && (
                <TableHead>
                  <span className="sr-only">Ações</span>
                </TableHead>
              )}
            </TableRow>
          </TableHeader>
          <TableBody>
            {linhas.map((l) => (
              <TableRow key={l.id} aria-label={l.cliente}>
                <TableCell className="font-medium">
                  <Link to={l.linkDoCliente} className="underline-offset-4 hover:underline">
                    {l.cliente}
                  </Link>
                </TableCell>
                <TableCell>{l.plano}</TableCell>
                <TableCell>{l.ciclo}</TableCell>
                <TableCell className={cn(l.destaque && 'font-medium')}>{l.situacao}</TableCell>
                {comAcoes && <TableCell>{acoes(l, 'justify-end')}</TableCell>}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
      <ul className="flex flex-col gap-3 md:hidden">
        {linhas.map((l) => (
          <li
            key={l.id}
            aria-label={l.cliente}
            className="flex flex-col gap-1 rounded-md border border-border p-4"
          >
            <Link to={l.linkDoCliente} className="text-sm font-medium">
              {l.cliente}
            </Link>
            <span className="text-sm">{l.plano}</span>
            <span className="text-xs text-muted-foreground">{l.ciclo}</span>
            <span className={cn('text-sm', l.destaque && 'font-medium')}>{l.situacao}</span>
            {acoes(l, 'mt-2')}
          </li>
        ))}
      </ul>
    </>
  )
}
