// Esqueletos das Pendências (telas 10 a 12), só apresentação: abas com contador, tabela com uma
// ação por linha, diálogo de corrigir status e painel de atribuir barbeiro.
import { CreditCard } from 'lucide-react'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import {
  Sheet,
  SheetBody,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { Label } from '@/components/ui/label'
import { cn } from '@/lib/utils'

export interface AbaDePendencia {
  id: string
  rotulo: string
  contador: number
}

export function AbasDePendencias({ abas, ativa }: { abas: AbaDePendencia[]; ativa: string }) {
  return (
    <div role="tablist" className="flex gap-6 overflow-x-auto border-b border-border">
      {abas.map((a) => {
        const selecionada = a.id === ativa
        return (
          <button
            key={a.id}
            type="button"
            role="tab"
            aria-selected={selecionada}
            className={cn(
              '-mb-px flex items-center gap-2 border-b-2 py-2.5 text-sm font-medium whitespace-nowrap',
              selecionada
                ? 'border-primary text-foreground'
                : 'border-transparent text-muted-foreground',
            )}
          >
            {a.rotulo}
            <span
              className={cn(
                'rounded-full px-1.5 text-xs',
                selecionada ? 'bg-primary-subtle text-primary' : 'bg-muted text-muted-foreground',
              )}
            >
              {a.contador}
            </span>
          </button>
        )
      })}
    </div>
  )
}

export interface LinhaSemPagamento {
  id: string
  atendimento: string
  cliente: string
  barbeiroUnidade: string
  servicos: string
  valorDevido: string
}

export function TabelaSemPagamento({
  explicacao,
  aReceber,
  linhas,
}: {
  explicacao: string
  aReceber: string
  linhas: LinhaSemPagamento[]
}) {
  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="text-sm text-muted-foreground">{explicacao}</p>
        <p className="text-sm text-muted-foreground">
          A receber <span className="text-base font-semibold text-foreground">{aReceber}</span>
        </p>
      </div>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>Atendimento</TableHead>
            <TableHead>Cliente</TableHead>
            <TableHead>Barbeiro · unidade</TableHead>
            <TableHead>Serviços</TableHead>
            <TableHead className="text-right">Valor devido</TableHead>
            <TableHead>
              <span className="sr-only">Ação</span>
            </TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {linhas.map((l) => (
            <TableRow key={l.id}>
              <TableCell className="font-medium">{l.atendimento}</TableCell>
              <TableCell>{l.cliente}</TableCell>
              <TableCell className="text-muted-foreground">{l.barbeiroUnidade}</TableCell>
              <TableCell>{l.servicos}</TableCell>
              <TableCell className="text-right font-semibold">{l.valorDevido}</TableCell>
              <TableCell className="text-right">
                <Button variant="secondary">
                  <CreditCard aria-hidden />
                  Registrar pagamento
                </Button>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </div>
  )
}

export interface OpcaoDeCorrecao {
  id: string
  titulo: string
  efeito: string
}

export function DialogoDeCorrigirStatus({
  aberto,
  aoMudarAbertura,
  subtitulo,
  opcoes,
  selecionada,
  aoEscolher,
  salvando,
  aoSalvar,
  podeDevolverMesmoAssim,
  devolverMesmoAssim,
  aoDevolverMesmoAssim,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  opcoes: OpcaoDeCorrecao[]
  selecionada: string
  aoEscolher?: (id: string) => void
  salvando?: boolean
  /** Cancelado pelo cliente fora do prazo, com crédito: só o ADMIN (P35). */
  podeDevolverMesmoAssim?: boolean
  devolverMesmoAssim?: boolean
  aoDevolverMesmoAssim?: (devolver: boolean) => void
  aoSalvar?: () => void
}) {
  return (
    <Dialog open={aberto} onOpenChange={aoMudarAbertura}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Corrigir status</DialogTitle>
          <DialogDescription>{subtitulo}</DialogDescription>
        </DialogHeader>
        <div role="radiogroup" aria-label="Novo status" className="flex flex-col gap-2">
          {opcoes.map((o) => (
            <button
              key={o.id}
              type="button"
              role="radio"
              aria-checked={o.id === selecionada}
              onClick={() => aoEscolher?.(o.id)}
              className={cn(
                'flex cursor-pointer flex-col gap-1 rounded-md p-4 text-left focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                o.id === selecionada
                  ? 'border-2 border-primary bg-primary-subtle'
                  : 'border border-border',
              )}
            >
              <span className="text-sm font-medium">{o.titulo}</span>
              <span className="text-xs text-muted-foreground">{o.efeito}</span>
            </button>
          ))}
        </div>
        {podeDevolverMesmoAssim && (
          <div className="flex items-center gap-2">
            <Checkbox
              id="corrigir-devolver-mesmo-assim"
              checked={devolverMesmoAssim}
              onCheckedChange={(v) => aoDevolverMesmoAssim?.(v === true)}
            />
            <Label htmlFor="corrigir-devolver-mesmo-assim" className="font-normal">
              Devolver o crédito mesmo assim
            </Label>
          </div>
        )}
        <Aviso>A correção fica no histórico, em nome de quem fez.</Aviso>
        <DialogFooter>
          <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
            Cancelar
          </Button>
          <Button disabled={!selecionada || salvando} onClick={aoSalvar}>
            Salvar correção
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export function PainelDeAtribuirBarbeiro({
  aberto,
  aoMudarAbertura,
  subtitulo,
  motivo,
  barbeirosLivres,
  quemNaoAparece,
  selecionado,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  motivo: string
  barbeirosLivres: { id: string; nome: string; descricao: string }[]
  quemNaoAparece: string
  selecionado: string
}) {
  const nome = barbeirosLivres.find((b) => b.id === selecionado)?.nome ?? ''
  return (
    <Sheet open={aberto} onOpenChange={aoMudarAbertura}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>Atribuir barbeiro</SheetTitle>
          <SheetDescription>{subtitulo}</SheetDescription>
        </SheetHeader>
        <SheetBody className="flex flex-col gap-4">
          <Aviso tipo="atencao">{motivo}</Aviso>
          <div role="radiogroup" className="flex flex-col gap-2">
            {barbeirosLivres.map((b) => (
              <div
                key={b.id}
                role="radio"
                aria-checked={b.id === selecionado}
                className={cn(
                  'flex flex-col rounded-md p-4',
                  b.id === selecionado
                    ? 'border-2 border-primary bg-primary-subtle'
                    : 'border border-border',
                )}
              >
                <span className="text-sm font-medium">{b.nome}</span>
                <span className="text-xs text-muted-foreground">{b.descricao}</span>
              </div>
            ))}
          </div>
          <p className="text-xs text-muted-foreground">{quemNaoAparece}</p>
          <Aviso>
            O preço gravado e o crédito reservado não mudam. O cliente é avisado no app.
          </Aviso>
        </SheetBody>
        <SheetFooter className="justify-between">
          <Button variant="outline-destructive">Cancelar pela barbearia</Button>
          <Button>Atribuir a {nome}</Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  )
}
