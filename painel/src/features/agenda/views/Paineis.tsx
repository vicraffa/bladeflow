// Esqueletos dos painéis e diálogos da Agenda (telas 04, 07 e 08), só apresentação. Recebem o
// que a tela mostra (textos e valores já formatados); os ViewModels entram com a API da agenda.
import { useState } from 'react'
import { Check, ChevronLeft, CreditCard, X } from 'lucide-react'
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
  /** Linha pequena sob o valor (ex.: serviços cobertos pela assinatura). */
  detalheDoValor?: string
}

export interface OpcaoDeHorario {
  hora: string
  estado: 'livre' | 'selecionado' | 'indisponivel' | 'encaixe'
  /** Explicação do estado (ex.: fora da jornada). */
  dica?: string
}

function SecaoNumerada({
  numero,
  titulo,
  oculta,
  children,
}: {
  numero: number
  titulo: string
  /** No celular, só a seção do passo atual aparece (rodada 1). */
  oculta?: boolean
  children: React.ReactNode
}) {
  return (
    <section
      className={cn(
        'flex flex-col gap-3 border-b border-border pb-6 last:border-0',
        oculta && 'max-md:hidden',
        'max-md:border-0',
      )}
    >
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
  /** "Novo agendamento" ou "Encaixe". */
  titulo?: string
  subtitulo: string
  cliente: { nome: string; detalhe: string; etiqueta?: TipoDeEtiqueta }
  /** Busca e cadastro rápido; sem ele, só o cartão do cliente (prévia). */
  secaoDoCliente?: React.ReactNode
  servicos: { id: string; rotulo: string; marcado: boolean }[]
  aoMarcarServico?: (id: string) => void
  duracaoTotal: string
  barbeiros: OpcaoDeBarbeiro[]
  barbeiroSelecionado: string
  aoEscolherBarbeiro?: (id: string) => void
  quemFicouDeFora?: string
  /** Escolha da data, antes dos horários. */
  data?: React.ReactNode
  horarios: OpcaoDeHorario[]
  aoEscolherHorario?: (hora: string) => void
  ajudaDoHorario: string
  /** Confirmação do encaixe, avulso no limite do plano, erros do passo. */
  avisos?: React.ReactNode
  resumo: { titulo: string; itens: ItemDeValor[]; total: string }
  podeConfirmar?: boolean
  /** Celular: passo atual (0 a 4) e quais passos estão completos; sem eles, o painel controla. */
  passo?: number
  aoMudarPasso?: (passo: number) => void
  passosCompletos?: boolean[]
  confirmando?: boolean
  aoConfirmar?: () => void
}

export function PainelDeNovoAgendamento(p: PainelDeNovoAgendamentoProps) {
  const t = textos.novoAg
  const [passoInterno, setPassoInterno] = useState(0)
  const passo = p.passo ?? passoInterno
  const irPara = p.aoMudarPasso ?? setPassoInterno
  const ultimo = t.passos.length - 1
  const completo = p.passosCompletos?.[passo] ?? true
  return (
    <Sheet open={p.aberto} onOpenChange={p.aoMudarAbertura}>
      <SheetContent>
        <SheetHeader>
          <SheetTitle>{p.titulo ?? textos.novoAgendamento}</SheetTitle>
          <SheetDescription>{p.subtitulo}</SheetDescription>
        </SheetHeader>
        <SheetBody className="flex flex-col gap-6">
          <div className="flex flex-col gap-2 md:hidden">
            <span className="text-xs text-muted-foreground">
              {t.passoDe(passo + 1, t.passos.length)}
            </span>
            <div
              role="progressbar"
              aria-label={t.progresso}
              aria-valuemin={1}
              aria-valuemax={t.passos.length}
              aria-valuenow={passo + 1}
              className="h-1 rounded-full bg-muted"
            >
              <div
                className="h-1 rounded-full bg-primary transition-all"
                style={{ width: `${((passo + 1) / t.passos.length) * 100}%` }}
              />
            </div>
          </div>
          <SecaoNumerada numero={1} titulo={t.passos[0] ?? ''} oculta={passo !== 0}>
            {p.secaoDoCliente ?? <CartaoDeCliente {...p.cliente} />}
          </SecaoNumerada>
          <SecaoNumerada numero={2} titulo={t.passos[1] ?? ''} oculta={passo !== 1}>
            {p.servicos.map((s) => (
              <div key={s.id} className="flex items-center gap-2">
                <Checkbox
                  id={`srv-${s.id}`}
                  checked={s.marcado}
                  onCheckedChange={() => p.aoMarcarServico?.(s.id)}
                />
                <Label htmlFor={`srv-${s.id}`} className="font-normal">
                  {s.rotulo}
                </Label>
              </div>
            ))}
            <p className="text-xs text-muted-foreground">{p.duracaoTotal}</p>
          </SecaoNumerada>
          <SecaoNumerada numero={3} titulo={t.passos[2] ?? ''} oculta={passo !== 2}>
            <div role="radiogroup" aria-label={t.passos[2]} className="flex flex-col gap-2">
              {p.barbeiros.map((b) => {
                const selecionado = b.id === p.barbeiroSelecionado
                return (
                  <button
                    key={b.id}
                    type="button"
                    role="radio"
                    aria-checked={selecionado}
                    onClick={() => p.aoEscolherBarbeiro?.(b.id)}
                    className={cn(
                      'flex cursor-pointer items-center gap-3 rounded-md p-4 text-left focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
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
                    <span className="flex min-w-0 flex-1 flex-col gap-1 sm:flex-row sm:items-center sm:gap-3">
                      <span className="flex min-w-0 flex-1 flex-col">
                        <span className="text-sm font-medium">{b.nome}</span>
                        <span className="text-xs text-muted-foreground">{b.descricao}</span>
                      </span>
                      <span className="flex flex-col sm:items-end sm:text-right">
                        <span className="text-sm font-medium whitespace-nowrap">{b.valor}</span>
                        {b.detalheDoValor && (
                          <span className="text-xs text-muted-foreground">{b.detalheDoValor}</span>
                        )}
                      </span>
                    </span>
                  </button>
                )
              })}
            </div>
            {p.quemFicouDeFora && (
              <p className="text-xs text-muted-foreground">{p.quemFicouDeFora}</p>
            )}
          </SecaoNumerada>
          <SecaoNumerada numero={4} titulo={t.passos[3] ?? ''} oculta={passo !== 3}>
            {p.data}
            <div role="radiogroup" aria-label={t.passos[3]} className="flex flex-wrap gap-2">
              {p.horarios.map((h) => (
                <button
                  key={h.hora}
                  type="button"
                  role="radio"
                  aria-checked={h.estado === 'selecionado'}
                  disabled={h.estado === 'indisponivel'}
                  title={h.dica}
                  onClick={() => p.aoEscolherHorario?.(h.hora)}
                  className={cn(
                    'flex h-9 w-19 items-center justify-center rounded-md text-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                    h.estado === 'selecionado' && 'bg-primary font-medium text-primary-foreground',
                    h.estado === 'livre' && 'cursor-pointer border border-input',
                    h.estado === 'encaixe' &&
                      'cursor-pointer border border-dashed border-input bg-agenda-fora-jornada',
                    h.estado === 'indisponivel' && 'bg-muted text-muted-foreground line-through',
                  )}
                >
                  {h.hora}
                </button>
              ))}
            </div>
            <p className="text-xs text-muted-foreground">{p.ajudaDoHorario}</p>
            {p.avisos}
          </SecaoNumerada>
          <SecaoNumerada numero={5} titulo={t.passos[4] ?? ''} oculta={passo !== 4}>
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
          {passo > 0 ? (
            <Button variant="outline" className="md:hidden" onClick={() => irPara(passo - 1)}>
              <ChevronLeft aria-hidden />
              {t.voltar}
            </Button>
          ) : null}
          <Button
            variant="outline"
            className={cn(passo > 0 && 'max-md:hidden')}
            onClick={() => p.aoMudarAbertura(false)}
          >
            {t.cancelar}
          </Button>
          {passo < ultimo && (
            <Button
              className="flex-1 md:hidden"
              disabled={!completo}
              onClick={() => irPara(passo + 1)}
            >
              {t.continuar}
            </Button>
          )}
          <Button
            className={cn('flex-1', passo < ultimo && 'max-md:hidden')}
            disabled={p.podeConfirmar === false || p.confirmando}
            onClick={p.aoConfirmar}
          >
            <Check aria-hidden />
            {p.confirmando ? t.confirmando : t.confirmar}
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
  /** Pagamento válido (ou "nada a cobrar"); sem ele, o bloco "Sem pagamento registrado". */
  pagamento?: { titulo: string; detalhe: string } | null
  historico: { texto: string; quando: string; riscado?: boolean }[]
  /** Texto do "Sem pagamento registrado" (a Minha agenda do barbeiro não registra). */
  ajudaSemPagamento?: string
  /** Sem as ações, os botões somem (estados finais e ações que chegam em outro PR). */
  aoConcluir?: () => void
  aoNaoCompareceu?: () => void
  aoCorrigir?: () => void
  aoCancelar?: () => void
  aoVerFicha?: () => void
  aoAdicionarDesconto?: () => void
  aoRegistrarPagamento?: () => void
  aoCorrigirPagamento?: () => void
  aoAnularPagamento?: () => void
  mudando?: boolean
}

export function PainelDeDetalhe(p: PainelDeDetalheProps) {
  const t = textos.detalhe
  const temAcaoDeStatus = p.aoConcluir != null || p.aoNaoCompareceu != null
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
            {p.status === 'NAO_ATUALIZADO' && p.aoCorrigir && (
              <Button variant="outline" onClick={p.aoCorrigir} disabled={p.mudando}>
                {t.corrigirStatus}
              </Button>
            )}
            {p.status !== 'NAO_ATUALIZADO' && temAcaoDeStatus && (
              <>
                <div className="grid grid-cols-2 gap-2">
                  <Button disabled={!p.iniciado || p.mudando} onClick={p.aoConcluir}>
                    <Check aria-hidden />
                    {t.concluir}
                  </Button>
                  <Button
                    variant="outline"
                    disabled={!p.iniciado || p.mudando}
                    onClick={p.aoNaoCompareceu}
                  >
                    <X aria-hidden />
                    {t.naoCompareceu}
                  </Button>
                </div>
                {!p.iniciado && (
                  <p className="text-xs text-muted-foreground">{t.soDepoisDoInicio}</p>
                )}
              </>
            )}
          </section>
          <section className="flex flex-col gap-3 border-b border-border pb-6">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold">{t.cliente}</h3>
              {p.aoVerFicha && (
                <Button variant="link" onClick={p.aoVerFicha}>
                  {t.verFicha}
                </Button>
              )}
            </div>
            <CartaoDeCliente nome={p.cliente} {...p.dadosDoCliente} />
          </section>
          <section className="flex flex-col gap-3 border-b border-border pb-6 last:border-0">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold">{t.servicosEValores}</h3>
              {p.aoAdicionarDesconto && (
                <Button variant="link" onClick={p.aoAdicionarDesconto}>
                  {t.adicionarDesconto}
                </Button>
              )}
            </div>
            <ListaDeValores itens={p.itens} total={p.valorDevido} rotuloTotal={t.valorDevido} />
            {p.pagamento ? (
              <div className="flex flex-wrap items-center gap-3 rounded-md border border-border p-4">
                <CreditCard className="size-4 text-status-concluido-texto" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col">
                  <span className="text-sm font-medium">{p.pagamento.titulo}</span>
                  <span className="text-xs text-muted-foreground">{p.pagamento.detalhe}</span>
                </div>
                {p.aoCorrigirPagamento && (
                  <Button variant="outline" size="sm" onClick={p.aoCorrigirPagamento}>
                    {t.corrigirPagamento}
                  </Button>
                )}
                {p.aoAnularPagamento && (
                  <Button variant="ghost" size="sm" onClick={p.aoAnularPagamento}>
                    {t.anularPagamento}
                  </Button>
                )}
              </div>
            ) : (
              <div className="flex flex-wrap items-center gap-3 rounded-md border border-dashed border-input p-4">
                <CreditCard className="size-4 text-muted-foreground" aria-hidden />
                <div className="flex min-w-0 flex-1 flex-col">
                  <span className="text-sm font-medium">{t.semPagamento}</span>
                  <span className="text-xs text-muted-foreground">
                    {p.ajudaSemPagamento ?? t.semPagamentoAjuda}
                  </span>
                </div>
                {p.aoRegistrarPagamento && (
                  <Button variant="secondary" onClick={p.aoRegistrarPagamento}>
                    {t.registrarPagamento}
                  </Button>
                )}
              </div>
            )}
          </section>
          {p.historico.length > 0 && (
            <section className="flex flex-col gap-3">
              <h3 className="text-base font-semibold">{t.historico}</h3>
              <ul className="flex flex-col gap-3">
                {p.historico.map((h) => (
                  <li key={h.texto + h.quando} className="flex gap-3">
                    <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-input" />
                    <span className="flex flex-col">
                      <span
                        className={cn('text-sm', h.riscado && 'text-muted-foreground line-through')}
                      >
                        {h.texto}
                      </span>
                      <span className="text-xs text-muted-foreground">{h.quando}</span>
                    </span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </SheetBody>
        <SheetFooter className="justify-between">
          {p.aoCancelar ? (
            <Button variant="outline-destructive" onClick={p.aoCancelar} disabled={p.mudando}>
              {t.cancelar}
            </Button>
          ) : (
            <span />
          )}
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
  aoEscolherMotivo?: (motivo: 'cliente' | 'barbearia') => void
  avisoDeCredito: string
  foraDoPrazo: boolean
  podeDevolverMesmoAssim: boolean
  devolverMesmoAssim?: boolean
  aoDevolverMesmoAssim?: (devolver: boolean) => void
  cancelando?: boolean
  aoConfirmar?: () => void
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
            <button
              key={m}
              type="button"
              role="radio"
              aria-checked={p.motivo === m}
              onClick={() => p.aoEscolherMotivo?.(m)}
              className={cn(
                'cursor-pointer rounded-md p-3 text-left text-sm focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                p.motivo === m
                  ? 'border-2 border-primary bg-primary-subtle'
                  : 'border border-border',
              )}
            >
              {m === 'cliente' ? t.cliente : t.barbearia}
            </button>
          ))}
        </div>
        <Aviso tipo={p.foraDoPrazo ? 'atencao' : 'informacao'}>{p.avisoDeCredito}</Aviso>
        {p.podeDevolverMesmoAssim && (
          <div className="flex items-center gap-2">
            <Checkbox
              id="devolver-mesmo-assim"
              checked={p.devolverMesmoAssim}
              onCheckedChange={(v) => p.aoDevolverMesmoAssim?.(v === true)}
            />
            <Label htmlFor="devolver-mesmo-assim" className="font-normal">
              {t.devolverMesmoAssim}
            </Label>
          </div>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={() => p.aoMudarAbertura(false)}>
            {t.voltar}
          </Button>
          <Button variant="destructive" disabled={p.cancelando} onClick={p.aoConfirmar}>
            {t.confirmar}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
