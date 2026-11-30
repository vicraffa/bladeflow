// Esqueletos dos painéis e diálogos da Agenda (telas 04, 07 e 08), só apresentação. Recebem o
// que a tela mostra (textos e valores já formatados); os ViewModels entram com a API da agenda.
import { Check, CreditCard, X } from 'lucide-react'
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
import { Label } from '@/components/ui/label'
import {
  Sheet,
  SheetBody,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import { iniciais } from '@/lib/iniciais'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import type { StatusDoAgendamento as Status, TipoDeEtiqueta } from '../tipos'
import { Etiqueta } from './Etiqueta'
import { StatusDoAgendamento } from './StatusDoAgendamento'

export interface ItemDeValor {
  rotulo: string
  detalhe: string
  coberto: boolean
  valor: string
}

export interface OpcaoDeBarbeiro {
  id: string
  nome: string
  descricao: string
  valor: string
}

export interface OpcaoDeHorario {
  hora: string
  estado: 'livre' | 'selecionado' | 'indisponivel'
}

function SecaoNumerada({
  numero,
  titulo,
  children,
}: {
  numero: number
  titulo: string
  children: React.ReactNode
}) {
  return (
    <section className="flex flex-col gap-3 border-b border-border pb-6 last:border-0">
      <h3 className="flex items-center gap-2 text-base font-semibold">
        <span className="flex size-5 items-center justify-center rounded-full bg-foreground text-xs text-background">
          {numero}
        </span>
        {titulo}
      </h3>
      {children}
    </section>
  )
}

function CartaoDeCliente({
  nome,
  detalhe,
  etiqueta,
}: {
  nome: string
  detalhe: string
  etiqueta?: TipoDeEtiqueta
}) {
  return (
    <div className="flex items-center gap-3 rounded-md border border-border p-4">
      <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-muted text-sm font-medium">
        {iniciais(nome)}
      </span>
      <div className="flex min-w-0 flex-col gap-0.5">
        <span className="text-sm font-medium">{nome}</span>
        <span className="text-xs text-muted-foreground">{detalhe}</span>
        {etiqueta && <Etiqueta tipo={etiqueta} />}
      </div>
    </div>
  )
}

function ListaDeValores({
  itens,
  total,
  rotuloTotal,
}: {
  itens: ItemDeValor[]
  total: string
  rotuloTotal: string
}) {
  return (
    <div className="flex flex-col gap-3">
      {itens.map((i) => (
        <div key={i.rotulo} className="flex items-start justify-between gap-3">
          <div className="flex flex-col">
            <span className="text-sm">{i.rotulo}</span>
            <span
              className={cn(
                'text-xs',
                i.coberto ? 'text-status-concluido-texto' : 'text-muted-foreground',
              )}
            >
              {i.detalhe}
            </span>
          </div>
          <span className="text-sm whitespace-nowrap">{i.valor}</span>
        </div>
      ))}
      <div className="flex items-center justify-between border-t border-border pt-3">
        <span className="text-sm font-semibold">{rotuloTotal}</span>
        <span className="text-base font-semibold">{total}</span>
      </div>
    </div>
  )
}

export interface PainelDeNovoAgendamentoProps {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  cliente: { nome: string; detalhe: string; etiqueta?: TipoDeEtiqueta }
  servicos: { id: string; rotulo: string; marcado: boolean }[]
  duracaoTotal: string
  barbeiros: OpcaoDeBarbeiro[]
  barbeiroSelecionado: string
  quemFicouDeFora?: string
  horarios: OpcaoDeHorario[]
  ajudaDoHorario: string
  resumo: { titulo: string; itens: ItemDeValor[]; total: string }
}

export function PainelDeNovoAgendamento(p: PainelDeNovoAgendamentoProps) {
  const t = textos.novoAg
  return (
    <Sheet open={p.aberto} onOpenChange={p.aoMudarAbertura}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>{textos.novoAgendamento}</SheetTitle>
          <SheetDescription>{p.subtitulo}</SheetDescription>
        </SheetHeader>
        <SheetBody className="flex flex-col gap-6">
          <SecaoNumerada numero={1} titulo={t.passos[0] ?? ''}>
            <CartaoDeCliente {...p.cliente} />
          </SecaoNumerada>
          <SecaoNumerada numero={2} titulo={t.passos[1] ?? ''}>
            {p.servicos.map((s) => (
              <div key={s.id} className="flex items-center gap-2">
                <Checkbox id={`srv-${s.id}`} checked={s.marcado} />
                <Label htmlFor={`srv-${s.id}`} className="font-normal">
                  {s.rotulo}
                </Label>
              </div>
            ))}
            <p className="text-xs text-muted-foreground">{p.duracaoTotal}</p>
          </SecaoNumerada>
          <SecaoNumerada numero={3} titulo={t.passos[2] ?? ''}>
            <div role="radiogroup" className="flex flex-col gap-2">
              {p.barbeiros.map((b) => {
                const selecionado = b.id === p.barbeiroSelecionado
                return (
                  <div
                    key={b.id}
                    role="radio"
                    aria-checked={selecionado}
                    className={cn(
                      'flex items-center gap-3 rounded-md p-4',
                      selecionado
                        ? 'border-2 border-primary bg-primary-subtle'
                        : 'border border-border',
                    )}
                  >
                    <span
                      className={cn(
                        'size-4 shrink-0 rounded-full border',
                        selecionado ? 'border-4 border-primary' : 'border-input',
                      )}
                    />
                    <span className="flex min-w-0 flex-1 flex-col">
                      <span className="text-sm font-medium">{b.nome}</span>
                      <span className="text-xs text-muted-foreground">{b.descricao}</span>
                    </span>
                    <span className="text-sm font-medium whitespace-nowrap">{b.valor}</span>
                  </div>
                )
              })}
            </div>
            {p.quemFicouDeFora && (
              <p className="text-xs text-muted-foreground">{p.quemFicouDeFora}</p>
            )}
          </SecaoNumerada>
          <SecaoNumerada numero={4} titulo={t.passos[3] ?? ''}>
            <div className="flex flex-wrap gap-2">
              {p.horarios.map((h) => (
                <span
                  key={h.hora}
                  className={cn(
                    'flex h-9 w-19 items-center justify-center rounded-md text-sm',
                    h.estado === 'selecionado' && 'bg-primary font-medium text-primary-foreground',
                    h.estado === 'livre' && 'border border-input',
                    h.estado === 'indisponivel' && 'bg-muted text-muted-foreground line-through',
                  )}
                >
                  {h.hora}
                </span>
              ))}
            </div>
            <p className="text-xs text-muted-foreground">{p.ajudaDoHorario}</p>
          </SecaoNumerada>
          <SecaoNumerada numero={5} titulo={t.passos[4] ?? ''}>
            <div className="flex flex-col gap-3 rounded-md bg-muted p-4">
              <p className="text-sm font-semibold">{p.resumo.titulo}</p>
              <ListaDeValores
                itens={p.resumo.itens}
                total={p.resumo.total}
                rotuloTotal={t.aPagar}
              />
            </div>
          </SecaoNumerada>
        </SheetBody>
        <SheetFooter>
          <Button variant="outline">{t.cancelar}</Button>
          <Button className="flex-1">
            <Check aria-hidden />
            {t.confirmar}
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  )
}

export interface PainelDeDetalheProps {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  cliente: string
  status: Status
  subtitulo: string
  ajudaDoAtendimento: string
  iniciado: boolean
  dadosDoCliente: { detalhe: string; etiqueta?: TipoDeEtiqueta }
  itens: ItemDeValor[]
  valorDevido: string
  historico: { texto: string; quando: string }[]
  aoCancelar?: () => void
}

export function PainelDeDetalhe(p: PainelDeDetalheProps) {
  const t = textos.detalhe
  return (
    <Sheet open={p.aberto} onOpenChange={p.aoMudarAbertura}>
      <SheetContent>
        <SheetHeader>
          <div className="flex flex-wrap items-center gap-3">
            <SheetTitle>{p.cliente}</SheetTitle>
            <StatusDoAgendamento status={p.status} />
          </div>
          <SheetDescription>{p.subtitulo}</SheetDescription>
        </SheetHeader>
        <SheetBody className="flex flex-col gap-6">
          <section className="flex flex-col gap-3 border-b border-border pb-6">
            <h3 className="text-base font-semibold">{t.atendimento}</h3>
            <p className="text-xs text-muted-foreground">{p.ajudaDoAtendimento}</p>
            {p.status === 'NAO_ATUALIZADO' ? (
              <Button variant="outline">{t.corrigirStatus}</Button>
            ) : (
              <div className="grid grid-cols-2 gap-2">
                <Button disabled={!p.iniciado}>
                  <Check aria-hidden />
                  {t.concluir}
                </Button>
                <Button variant="outline" disabled={!p.iniciado}>
                  <X aria-hidden />
                  {t.naoCompareceu}
                </Button>
              </div>
            )}
            <p className="text-xs text-muted-foreground">{t.soDepoisDoInicio}</p>
          </section>
          <section className="flex flex-col gap-3 border-b border-border pb-6">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold">{t.cliente}</h3>
              <Button variant="link">{t.verFicha}</Button>
            </div>
            <CartaoDeCliente nome={p.cliente} {...p.dadosDoCliente} />
          </section>
          <section className="flex flex-col gap-3 border-b border-border pb-6">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold">{t.servicosEValores}</h3>
              <Button variant="link">{t.adicionarDesconto}</Button>
            </div>
            <ListaDeValores itens={p.itens} total={p.valorDevido} rotuloTotal={t.valorDevido} />
            <div className="flex flex-wrap items-center gap-3 rounded-md border border-dashed border-input p-4">
              <CreditCard className="size-4 text-muted-foreground" aria-hidden />
              <div className="flex min-w-0 flex-1 flex-col">
                <span className="text-sm font-medium">{t.semPagamento}</span>
                <span className="text-xs text-muted-foreground">{t.semPagamentoAjuda}</span>
              </div>
              <Button variant="secondary">{t.registrarPagamento}</Button>
            </div>
          </section>
          <section className="flex flex-col gap-3">
            <h3 className="text-base font-semibold">{t.historico}</h3>
            <ul className="flex flex-col gap-3">
              {p.historico.map((h) => (
                <li key={h.texto + h.quando} className="flex gap-3">
                  <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-input" />
                  <span className="flex flex-col">
                    <span className="text-sm">{h.texto}</span>
                    <span className="text-xs text-muted-foreground">{h.quando}</span>
                  </span>
                </li>
              ))}
            </ul>
          </section>
        </SheetBody>
        <SheetFooter className="justify-between">
          <Button variant="outline-destructive" onClick={p.aoCancelar}>
            {t.cancelar}
          </Button>
          <Button variant="ghost" onClick={() => p.aoMudarAbertura(false)}>
            {t.fechar}
          </Button>
        </SheetFooter>
      </SheetContent>
    </Sheet>
  )
}

export interface DialogoDeCancelamentoProps {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  motivo: 'cliente' | 'barbearia'
  avisoDeCredito: string
  foraDoPrazo: boolean
  podeDevolverMesmoAssim: boolean
}

export function DialogoDeCancelamento(p: DialogoDeCancelamentoProps) {
  const t = textos.cancelamento
  return (
    <Dialog open={p.aberto} onOpenChange={p.aoMudarAbertura}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{p.subtitulo}</DialogDescription>
        </DialogHeader>
        <div role="radiogroup" aria-label={t.motivo} className="grid grid-cols-2 gap-2">
          {(['cliente', 'barbearia'] as const).map((m) => (
            <div
              key={m}
              role="radio"
              aria-checked={p.motivo === m}
              className={cn(
                'rounded-md p-3 text-sm',
                p.motivo === m
                  ? 'border-2 border-primary bg-primary-subtle'
                  : 'border border-border',
              )}
            >
              {m === 'cliente' ? t.cliente : t.barbearia}
            </div>
          ))}
        </div>
        <Aviso tipo={p.foraDoPrazo ? 'atencao' : 'informacao'}>{p.avisoDeCredito}</Aviso>
        {p.podeDevolverMesmoAssim && (
          <div className="flex items-center gap-2">
            <Checkbox id="devolver-mesmo-assim" />
            <Label htmlFor="devolver-mesmo-assim" className="font-normal">
              {t.devolverMesmoAssim}
            </Label>
          </div>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={() => p.aoMudarAbertura(false)}>
            {t.voltar}
          </Button>
          <Button variant="destructive">{t.confirmar}</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
