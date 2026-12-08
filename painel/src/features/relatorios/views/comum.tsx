// Peças dos Relatórios, só apresentação: abas por perfil, barra do período com o CSV, cartões de
// totais e tabela (no celular, cartões com rótulo e valor).
import { Download } from 'lucide-react'
import { NavLink } from 'react-router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Selecao } from '@/components/ui/selecao'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { cn } from '@/lib/utils'
import type { Visao } from '../model/relatorios'
import { textos } from '../textos'
import type { Atalho, FiltroDoRelatorioVM } from '../viewmodels/periodo'

export function AbasDosRelatorios({ abas, busca }: { abas: Visao[]; busca: string }) {
  if (abas.length < 2) return null
  return (
    <nav aria-label="Relatórios" className="flex gap-6 overflow-x-auto border-b border-border">
      {abas.map((aba) => (
        <NavLink
          key={aba}
          to={`/relatorios/${aba}${busca ? `?${busca}` : ''}`}
          className={({ isActive }) =>
            cn(
              '-mb-px border-b-2 py-2.5 text-sm font-medium whitespace-nowrap focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
              isActive
                ? 'border-primary text-foreground'
                : 'border-transparent text-muted-foreground hover:text-foreground',
            )
          }
        >
          {textos.abas[aba]}
        </NavLink>
      ))}
    </nav>
  )
}

export function BarraDoPeriodo({
  vm,
  csv,
  ajuda,
}: {
  vm: FiltroDoRelatorioVM
  csv?: string | null
  ajuda?: string
}) {
  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-col gap-3 md:flex-row md:items-end">
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="relatorio-periodo">{textos.periodo}</Label>
          <Selecao
            id="relatorio-periodo"
            className="md:w-48"
            value={vm.atalho}
            onChange={(e) => vm.escolherAtalho(e.target.value as Atalho)}
          >
            {vm.atalhos.map((a) => (
              <option key={a.id} value={a.id}>
                {a.rotulo}
              </option>
            ))}
          </Selecao>
        </div>
        {vm.atalho === 'personalizado' && (
          <div className="grid grid-cols-2 gap-3">
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="relatorio-de">{textos.de}</Label>
              <Input
                id="relatorio-de"
                type="date"
                value={vm.de}
                aria-invalid={vm.erro ? true : undefined}
                onChange={(e) => e.target.value && vm.mudarDe(e.target.value)}
              />
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="relatorio-ate">{textos.ate}</Label>
              <Input
                id="relatorio-ate"
                type="date"
                value={vm.ate}
                aria-invalid={vm.erro ? true : undefined}
                onChange={(e) => e.target.value && vm.mudarAte(e.target.value)}
              />
            </div>
          </div>
        )}
        <span className="text-sm text-muted-foreground md:pb-2.5">{vm.resumo}</span>
        {csv && (
          <Button asChild variant="outline" className="md:ml-auto">
            <a href={csv} download>
              <Download aria-hidden />
              {textos.exportar}
            </a>
          </Button>
        )}
      </div>
      {vm.erro && (
        <p role="alert" className="text-xs text-destructive">
          {vm.erro}
        </p>
      )}
      {ajuda && <p className="text-xs text-muted-foreground">{ajuda}</p>}
    </div>
  )
}

export function Cartoes({
  cartoes,
}: {
  cartoes: { rotulo: string; valor: string; detalhe?: string }[]
}) {
  return (
    <ul className="grid grid-cols-2 gap-3 lg:grid-cols-4 xl:grid-cols-5">
      {cartoes.map((c, i) => (
        <li
          key={c.rotulo}
          className={cn(
            'flex flex-col gap-1 rounded-lg border border-border bg-card p-4',
            i === 0 && 'border-primary/40',
          )}
        >
          <span className="text-xs text-muted-foreground">{c.rotulo}</span>
          <span className="text-xl font-semibold tabular-nums">{c.valor}</span>
          {c.detalhe && <span className="text-xs text-muted-foreground">{c.detalhe}</span>}
        </li>
      ))}
    </ul>
  )
}

export interface LinhaDaTabela {
  id: string
  celulas: React.ReactNode[]
}

/** Tabela no desktop; no celular, um cartão por linha com a primeira célula em destaque. */
export function TabelaDoRelatorio({
  titulo,
  colunas,
  linhas,
  numericasAPartirDe,
  vazio,
}: {
  titulo?: string
  colunas: string[]
  linhas: LinhaDaTabela[]
  numericasAPartirDe: number
  vazio: string
}) {
  const direita = (i: number) => (i >= numericasAPartirDe ? 'text-right tabular-nums' : undefined)
  return (
    <section aria-label={titulo} className="flex flex-col gap-3">
      {titulo && <h3 className="text-base font-semibold">{titulo}</h3>}
      {linhas.length === 0 ? (
        <p className="rounded-md border border-dashed border-input p-6 text-center text-sm text-muted-foreground">
          {vazio}
        </p>
      ) : (
        <>
          <div className="max-md:hidden">
            <Table>
              <TableHeader>
                <TableRow>
                  {colunas.map((c, i) => (
                    <TableHead key={c} className={direita(i)}>
                      {c}
                    </TableHead>
                  ))}
                </TableRow>
              </TableHeader>
              <TableBody>
                {linhas.map((l) => (
                  <TableRow key={l.id}>
                    {l.celulas.map((c, i) => (
                      <TableCell
                        key={colunas[i]}
                        className={cn(direita(i), i === 0 && 'font-medium')}
                      >
                        {c}
                      </TableCell>
                    ))}
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <ul className="flex flex-col gap-3 md:hidden">
            {linhas.map((l) => (
              <li key={l.id} className="flex flex-col gap-2 rounded-md border border-border p-4">
                <span className="text-sm font-semibold">{l.celulas[0]}</span>
                <dl className="grid grid-cols-2 gap-x-3 gap-y-1 text-xs">
                  {l.celulas.slice(1).map((c, i) => (
                    <div key={colunas[i + 1]} className="contents">
                      <dt className="text-muted-foreground">{colunas[i + 1]}</dt>
                      <dd className="text-right tabular-nums">{c}</dd>
                    </div>
                  ))}
                </dl>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

export function EstadoDoRelatorio({
  carregando,
  erro,
  tentarDeNovo,
  children,
}: {
  carregando: boolean
  erro: boolean
  tentarDeNovo: () => void
  children: React.ReactNode
}) {
  if (carregando) {
    return (
      <div className="flex flex-col gap-3" aria-busy="true">
        <Skeleton className="h-24" />
        <Skeleton className="h-48" />
      </div>
    )
  }
  if (erro) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm text-muted-foreground">{textos.erro}</p>
        <Button variant="outline" onClick={tentarDeNovo}>
          {textos.tentarDeNovo}
        </Button>
      </div>
    )
  }
  return <>{children}</>
}
