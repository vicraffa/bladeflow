// Ficha do cliente (rodada 3), só apresentação: cabeçalho, assinatura com saldos, dados e
// observações, histórico de atendimentos e de ciclos.
import { ChevronLeft } from 'lucide-react'
import { Link } from 'react-router'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Input } from '@/components/ui/input'
import { Skeleton } from '@/components/ui/skeleton'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { Paginacao } from '@/features/pendencias/views/Pendencias'
import { textos } from '../textos'
import type { DadosDoClienteVM, FichaVM } from '../viewmodels/useFichaVM'

const t = textos.ficha

export function Bloco({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <section
      aria-label={titulo}
      className="flex flex-col gap-4 rounded-lg border border-border bg-card p-5"
    >
      <h3 className="text-base font-semibold">{titulo}</h3>
      {children}
    </section>
  )
}

function Carregando() {
  return (
    <div className="flex flex-col gap-2" aria-busy="true">
      <Skeleton className="h-5 w-64 max-w-full" />
      <Skeleton className="h-16" />
    </div>
  )
}

function ErroComRetentativa({ texto, aoTentar }: { texto: string; aoTentar: () => void }) {
  return (
    <div className="flex flex-col items-start gap-3">
      <p className="text-sm text-muted-foreground">{texto}</p>
      <Button variant="outline" onClick={aoTentar}>
        {textos.tentarDeNovo}
      </Button>
    </div>
  )
}

export function VoltarParaClientes() {
  return (
    <Button asChild variant="link" className="self-start px-0">
      <Link to="/clientes">
        <ChevronLeft aria-hidden />
        {t.voltar}
      </Link>
    </Button>
  )
}

export function CabecalhoDaFicha({
  nome,
  telefone,
  semAcessoAoApp,
}: {
  nome: string
  telefone: string
  semAcessoAoApp: boolean
}) {
  return (
    <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
      <h2 className="text-2xl font-semibold">{nome}</h2>
      <span className="text-sm text-muted-foreground">{telefone}</span>
      {semAcessoAoApp && (
        <span className="rounded-full bg-muted px-2 py-0.5 text-xs text-muted-foreground">
          {textos.semAcessoAoApp}
        </span>
      )}
    </div>
  )
}

export function BlocoDaAssinatura({
  a,
  acoes,
}: {
  a: FichaVM['assinatura']
  /** Botões do ADMIN (contratar, renovar, cancelar, desfazer). */
  acoes?: React.ReactNode
}) {
  return (
    <Bloco titulo={t.assinatura}>
      {a.carregando ? (
        <Carregando />
      ) : a.erro ? (
        <ErroComRetentativa texto={t.erro} aoTentar={a.tentarDeNovo} />
      ) : !a.existe ? (
        <p className="text-sm text-muted-foreground">{t.semAssinatura}</p>
      ) : (
        <div className="flex flex-col gap-4">
          <div className="flex flex-col gap-1">
            <span className="text-sm font-medium">{a.plano}</span>
            <span className="text-sm text-muted-foreground">{a.situacao}</span>
            {a.ciclo && <span className="text-sm text-muted-foreground">{a.ciclo}</span>}
            {a.cicloFuturo && (
              <span className="text-sm text-muted-foreground">{a.cicloFuturo}</span>
            )}
          </div>
          {a.saldos.length > 0 && (
            <div className="flex flex-col gap-2">
              <h4 className="text-sm font-medium">{t.saldos}</h4>
              <ul className="flex flex-col divide-y divide-border rounded-md border border-border">
                {a.saldos.map((s) => (
                  <li key={s.id} className="flex flex-col gap-1 px-3 py-2">
                    <span className="text-sm">{s.nome}</span>
                    <span className="text-xs text-muted-foreground">{s.resumo.join(' · ')}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}
      {!a.carregando && !a.erro && acoes}
    </Bloco>
  )
}

export function BlocoDosDados({ vm }: { vm: DadosDoClienteVM }) {
  return (
    <Bloco titulo={t.dados}>
      <form
        className="flex flex-col gap-4"
        onSubmit={(e) => {
          e.preventDefault()
          void vm.salvar()
        }}
      >
        <Campo id="cliente-nome" rotulo={t.nome} erro={vm.erroDoNome}>
          <Input maxLength={120} value={vm.nome} onChange={(e) => vm.setNome(e.target.value)} />
        </Campo>
        <Campo id="cliente-telefone" rotulo={t.telefone} ajuda={t.telefoneAjuda}>
          <Input value={vm.telefone} readOnly disabled />
        </Campo>
        <div className="flex flex-col gap-1">
          <span className="text-sm font-medium">{t.acessoAoApp}</span>
          <span className="text-sm text-muted-foreground">{vm.acesso}</span>
        </div>
        <Campo
          id="cliente-observacoes"
          rotulo={t.observacoes}
          ajuda={vm.contador}
          erro={vm.erroDasObservacoes}
        >
          <textarea
            rows={4}
            className="w-full rounded-md border border-input bg-background px-3 py-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-1 focus-visible:ring-ring aria-invalid:border-destructive"
            value={vm.observacoes}
            onChange={(e) => vm.setObservacoes(e.target.value)}
          />
        </Campo>
        <Aviso>{t.observacoesAjuda}</Aviso>
        <Button type="submit" className="self-end" disabled={!vm.podeSalvar}>
          {vm.salvando ? t.salvando : t.salvar}
        </Button>
      </form>
    </Bloco>
  )
}

export function BlocoDosAtendimentos({ h }: { h: FichaVM['atendimentos'] }) {
  return (
    <Bloco titulo={t.atendimentos}>
      {h.carregando ? (
        <Carregando />
      ) : h.erro ? (
        <ErroComRetentativa texto={t.erroAtendimentos} aoTentar={h.tentarDeNovo} />
      ) : h.linhas.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t.semAtendimentos}</p>
      ) : (
        <>
          <div className="max-md:hidden">
            <Table>
              <TableHeader>
                <TableRow>
                  {t.colunasAtendimentos.map((c, i) => (
                    <TableHead key={c} className={i === 4 ? 'text-right' : undefined}>
                      {c}
                    </TableHead>
                  ))}
                </TableRow>
              </TableHeader>
              <TableBody>
                {h.linhas.map((l) => (
                  <TableRow key={l.id}>
                    <TableCell className="font-medium">
                      <Link to={l.link} className="underline-offset-4 hover:underline">
                        {l.data}
                      </Link>
                    </TableCell>
                    <TableCell>{l.servicos}</TableCell>
                    <TableCell className="text-muted-foreground">{l.barbeiroUnidade}</TableCell>
                    <TableCell>{l.status}</TableCell>
                    <TableCell className="text-right">{l.valor}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
          <ul className="flex flex-col divide-y divide-border md:hidden">
            {h.linhas.map((l) => (
              <li key={l.id} className="flex flex-col gap-0.5 py-2">
                <Link to={l.link} className="text-sm font-medium">
                  {l.data}
                </Link>
                <span className="text-sm">{l.servicos}</span>
                <span className="text-xs text-muted-foreground">
                  {l.barbeiroUnidade} · {l.status} · {l.valor}
                </span>
              </li>
            ))}
          </ul>
          {h.paginacao.visivel && (
            <Paginacao
              texto={h.paginacao.texto}
              aoAnterior={h.paginacao.anterior}
              aoProxima={h.paginacao.proxima}
            />
          )}
        </>
      )}
    </Bloco>
  )
}

export function BlocoDosCiclos({
  c,
  aoCorrigir,
}: {
  c: FichaVM['ciclos']
  /** Só o ADMIN corrige o pagamento do ciclo (P39). */
  aoCorrigir?: (id: string) => void
}) {
  if (!c.visivel) return null
  return (
    <Bloco titulo={t.ciclos}>
      {c.carregando ? (
        <Carregando />
      ) : c.erro ? (
        <ErroComRetentativa texto={t.erroCiclos} aoTentar={c.tentarDeNovo} />
      ) : (
        <ul className="flex flex-col divide-y divide-border">
          {c.linhas.map((l) => (
            <li key={l.id} className="flex flex-wrap items-baseline justify-between gap-2 py-2">
              <span className="flex flex-col">
                <span className="text-sm font-medium">{l.numero}</span>
                <span className="text-xs text-muted-foreground">{l.periodo}</span>
              </span>
              <span className="flex items-baseline gap-3">
                <span className="flex flex-col text-right">
                  <span className="text-sm">{l.preco}</span>
                  <span className="text-xs text-muted-foreground">{l.pagamento}</span>
                </span>
                {aoCorrigir && l.corrigivel && (
                  <Button
                    variant="link"
                    className="px-0"
                    aria-label={`Corrigir o pagamento do ${l.numero.toLowerCase()}`}
                    onClick={() => aoCorrigir(l.id)}
                  >
                    Corrigir
                  </Button>
                )}
              </span>
            </li>
          ))}
        </ul>
      )}
    </Bloco>
  )
}
