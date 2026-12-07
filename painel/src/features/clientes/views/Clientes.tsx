// Lista de clientes (rodada 3), só apresentação: busca, filtro, tabela no desktop e cartões no
// celular, com "Ver ficha" em cada linha.
import { ChevronRight, Search } from 'lucide-react'
import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Selecao } from '@/components/ui/selecao'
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
import type { LinhaDeCliente } from '../viewmodels/useClientesVM'

export function BarraDeClientes({
  texto,
  aoDigitar,
  ajuda,
  filtro,
  filtros,
  aoFiltrar,
  total,
}: {
  texto: string
  aoDigitar: (texto: string) => void
  ajuda?: string
  filtro: string
  filtros: { id: string; rotulo: string }[]
  aoFiltrar: (filtro: string) => void
  total?: string
}) {
  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <div className="relative md:w-96">
          <Search
            aria-hidden
            className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
          />
          <Input
            type="search"
            aria-label={textos.busca}
            aria-describedby={ajuda ? 'clientes-busca-ajuda' : undefined}
            placeholder={textos.busca}
            className="pl-9"
            value={texto}
            onChange={(e) => aoDigitar(e.target.value)}
          />
        </div>
        <Selecao
          aria-label={textos.filtro}
          className="md:w-56"
          value={filtro}
          onChange={(e) => aoFiltrar(e.target.value)}
        >
          {filtros.map((f) => (
            <option key={f.id} value={f.id}>
              {f.rotulo}
            </option>
          ))}
        </Selecao>
        {total && <span className="text-sm text-muted-foreground md:ml-auto">{total}</span>}
      </div>
      {ajuda && (
        <p id="clientes-busca-ajuda" className="text-xs text-muted-foreground">
          {ajuda}
        </p>
      )}
    </div>
  )
}

function Assinatura({ l }: { l: LinhaDeCliente }) {
  return (
    <span className="flex flex-col">
      <span className={cn('text-sm', l.semAssinatura && 'text-muted-foreground')}>
        {l.assinatura}
      </span>
      {l.semAcessoAoApp && (
        <span className="text-xs text-muted-foreground">{textos.semAcessoAoApp}</span>
      )}
    </span>
  )
}

export function TabelaDeClientes({ linhas }: { linhas: LinhaDeCliente[] }) {
  return (
    <>
      <div className="max-md:hidden">
        <Table>
          <TableHeader>
            <TableRow>
              {textos.colunas.map((c) => (
                <TableHead key={c}>{c}</TableHead>
              ))}
              <TableHead>
                <span className="sr-only">Ação</span>
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {linhas.map((l) => (
              <TableRow key={l.id}>
                <TableCell>
                  <span className="flex flex-col">
                    <span className="font-medium">{l.nome}</span>
                    <span className="text-xs text-muted-foreground">{l.telefone}</span>
                  </span>
                </TableCell>
                <TableCell>
                  <Assinatura l={l} />
                </TableCell>
                <TableCell>{l.ultimoAtendimento}</TableCell>
                <TableCell>{l.proximoAgendamento}</TableCell>
                <TableCell className="text-right">
                  <Button asChild variant="secondary">
                    <Link to={l.linkDaFicha} aria-label={textos.verFichaDe(l.nome)}>
                      {textos.verFicha}
                    </Link>
                  </Button>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
      <ul className="flex flex-col gap-3 md:hidden">
        {linhas.map((l) => (
          <li key={l.id}>
            <Link
              to={l.linkDaFicha}
              aria-label={textos.verFichaDe(l.nome)}
              className="flex items-center gap-3 rounded-md border border-border p-4 focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
            >
              <span className="flex min-w-0 flex-1 flex-col gap-1">
                <span className="text-sm font-medium">{l.nome}</span>
                <span className="text-xs text-muted-foreground">{l.telefone}</span>
                <Assinatura l={l} />
                {l.ultimoAtendimento !== textos.nenhum && (
                  <span className="text-xs text-muted-foreground">
                    {textos.colunas[2]}: {l.ultimoAtendimento}
                  </span>
                )}
                {l.proximoAgendamento !== textos.nenhum && (
                  <span className="text-xs text-muted-foreground">
                    {textos.colunas[3]}: {l.proximoAgendamento}
                  </span>
                )}
              </span>
              <ChevronRight aria-hidden className="size-4 shrink-0 text-muted-foreground" />
            </Link>
          </li>
        ))}
      </ul>
    </>
  )
}
