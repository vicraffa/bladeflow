// Registrar pagamento (telas 13 e 15), só apresentação: valor a cobrar fechado no valor devido,
// forma única em blocos, gorjeta opcional na mesma forma e o total recebido. Sem troco.
import { Banknote, Check, CreditCard } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { cn } from '@/lib/utils'
import { textos, type FormaDePagamento } from '../textos'
import { IconePix } from './IconePix'

const icones: Record<FormaDePagamento, React.ComponentType<{ className?: string }>> = {
  DINHEIRO: Banknote,
  PIX: IconePix,
  CARTAO: CreditCard,
}

export interface DialogoDeRegistrarPagamentoProps {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  itens: { rotulo: string; detalhe: string; valor: string }[]
  valorACobrar: string
  forma: FormaDePagamento
  aoEscolherForma: (forma: FormaDePagamento) => void
  gorjeta: string
  ajudaDaGorjeta: string
  totalRecebido: string
  detalheDoTotal: string
}

export function DialogoDeRegistrarPagamento(p: DialogoDeRegistrarPagamentoProps) {
  const t = textos.registrar
  const nomeDaForma = textos.formas[p.forma]
  return (
    <Dialog open={p.aberto} onOpenChange={p.aoMudarAbertura}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{p.subtitulo}</DialogDescription>
        </DialogHeader>
        <div className="flex flex-col gap-2">
          {p.itens.map((i) => (
            <div key={i.rotulo} className="flex items-start justify-between gap-3">
              <span className="flex flex-col">
                <span className="text-sm">{i.rotulo}</span>
                <span className="text-xs text-muted-foreground">{i.detalhe}</span>
              </span>
              <span className="text-sm">{i.valor}</span>
            </div>
          ))}
          <div className="flex items-center justify-between border-b border-border pb-2">
            <span className="text-sm text-muted-foreground">{t.desconto}</span>
            <Button variant="link">{t.aplicarDesconto}</Button>
          </div>
          <div className="flex items-start justify-between gap-3">
            <span className="flex flex-col">
              <span className="text-sm font-semibold">{t.valorACobrar}</span>
              <span className="text-xs text-muted-foreground">{t.valorACobrarAjuda}</span>
            </span>
            <span className="text-base font-semibold whitespace-nowrap">{p.valorACobrar}</span>
          </div>
        </div>
        <fieldset className="flex flex-col gap-2">
          <legend className="pb-2 text-sm font-medium">{t.forma}</legend>
          <div role="radiogroup" className="grid grid-cols-3 gap-2">
            {(Object.keys(icones) as FormaDePagamento[]).map((forma) => {
              const Icone = icones[forma]
              const selecionada = forma === p.forma
              return (
                <button
                  key={forma}
                  type="button"
                  role="radio"
                  aria-checked={selecionada}
                  onClick={() => p.aoEscolherForma(forma)}
                  className={cn(
                    'flex cursor-pointer flex-col items-center gap-2 rounded-md py-4 text-sm font-medium focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                    selecionada
                      ? 'border-2 border-primary bg-primary-subtle text-primary'
                      : 'border border-border text-foreground',
                  )}
                >
                  <Icone className="size-4" />
                  {textos.formas[forma]}
                </button>
              )
            })}
          </div>
        </fieldset>
        <Campo id="gorjeta" rotulo={t.gorjeta} ajuda={p.ajudaDaGorjeta}>
          <Input inputMode="decimal" defaultValue={p.gorjeta} />
        </Campo>
        <div className="flex items-center justify-between gap-3 rounded-md bg-muted p-4">
          <span className="flex flex-col">
            <span className="text-sm font-semibold">{t.totalRecebido(nomeDaForma)}</span>
            <span className="text-xs text-muted-foreground">{p.detalheDoTotal}</span>
          </span>
          <span className="text-xl font-semibold whitespace-nowrap">{p.totalRecebido}</span>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => p.aoMudarAbertura(false)}>
            {t.cancelar}
          </Button>
          <Button>
            <Check aria-hidden />
            {t.registrar(p.totalRecebido, nomeDaForma)}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
