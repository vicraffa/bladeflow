// Registrar pagamento (telas 13 e 15): valor a cobrar fechado no valor devido, desconto pelo link,
// forma única em blocos, gorjeta opcional na mesma forma e o total recebido. Sem troco.
import { Banknote, Check, CreditCard } from 'lucide-react'
import { Aviso } from '@/components/ui/aviso'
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
import { Skeleton } from '@/components/ui/skeleton'
import { cn } from '@/lib/utils'
import { textos, type FormaDePagamento } from '../textos'
import { IconePix } from './IconePix'

const icones: Record<FormaDePagamento, React.ComponentType<{ className?: string }>> = {
  DINHEIRO: Banknote,
  PIX: IconePix,
  CARTAO: CreditCard,
}

export function EscolhaDaForma({
  forma,
  aoEscolher,
  legenda,
}: {
  forma: FormaDePagamento
  aoEscolher: (forma: FormaDePagamento) => void
  legenda: string
}) {
  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="pb-2 text-sm font-medium">{legenda}</legend>
      <div role="radiogroup" aria-label={legenda} className="grid grid-cols-3 gap-2">
        {(Object.keys(icones) as FormaDePagamento[]).map((f) => {
          const Icone = icones[f]
          const selecionada = f === forma
          return (
            <button
              key={f}
              type="button"
              role="radio"
              aria-checked={selecionada}
              onClick={() => aoEscolher(f)}
              className={cn(
                'flex cursor-pointer flex-col items-center gap-2 rounded-md py-4 text-sm font-medium focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                selecionada
                  ? 'border-2 border-primary bg-primary-subtle text-primary'
                  : 'border border-border text-foreground',
              )}
            >
              <Icone className="size-4" />
              {textos.formas[f]}
            </button>
          )
        })}
      </div>
    </fieldset>
  )
}

export interface DialogoDeRegistrarPagamentoProps {
  aberto: boolean
  fechar: () => void
  subtitulo: string
  itens: { rotulo: string; detalhe: string; valor: string }[]
  desconto: string
  valorACobrar: string
  nadaACobrar?: boolean
  forma: FormaDePagamento
  escolherForma: (forma: FormaDePagamento) => void
  gorjeta: string
  setGorjeta: (gorjeta: string) => void
  ajudaDaGorjeta: string
  erroDaGorjeta?: string
  totalRecebido: string
  detalheDoTotal: string
  podeRegistrar: boolean
  registrando?: boolean
  registrar: () => void | Promise<void>
  descontoAberto: boolean
  abrirDesconto: () => void
  fecharDesconto: () => void
  valorDoDesconto: string
  setValorDoDesconto: (valor: string) => void
  ajudaDoDesconto: string
  erroDoDesconto?: string
  motivoDoDesconto: string
  setMotivoDoDesconto: (motivo: string) => void
  podeAplicarDesconto: boolean
  aplicandoDesconto?: boolean
  aplicarDesconto: () => void | Promise<void>
  erroDoMotivoDoDesconto?: string
  carregando?: boolean
  erro?: boolean
  tentarDeNovo?: () => void
}

export function DialogoDeRegistrarPagamento(p: DialogoDeRegistrarPagamentoProps) {
  const t = textos.registrar
  const td = textos.desconto
  const nomeDaForma = textos.formas[p.forma]
  return (
    <Dialog open={p.aberto} onOpenChange={(aberto) => (aberto ? undefined : p.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{p.subtitulo}</DialogDescription>
        </DialogHeader>
        {p.erro ? (
          <div className="flex flex-col items-start gap-3">
            <p className="text-sm text-muted-foreground">{t.erroAoCarregar}</p>
            <Button variant="outline" onClick={p.tentarDeNovo}>
              {t.tentarDeNovo}
            </Button>
          </div>
        ) : p.carregando ? (
          <div className="flex flex-col gap-3" aria-busy="true">
            <Skeleton className="h-5 w-64" />
            <Skeleton className="h-24" />
          </div>
        ) : (
          <>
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
                <span className="text-sm text-muted-foreground">
                  {t.desconto} {p.desconto}
                </span>
                {!p.descontoAberto && (
                  <Button variant="link" onClick={p.abrirDesconto}>
                    {p.desconto ? t.alterarDesconto : t.aplicarDesconto}
                  </Button>
                )}
              </div>
              {p.descontoAberto && (
                <div className="flex flex-col gap-3 rounded-md border border-border p-3">
                  <Campo
                    id="desconto-valor"
                    rotulo={td.valor}
                    ajuda={p.ajudaDoDesconto}
                    erro={p.erroDoDesconto}
                  >
                    <Input
                      inputMode="decimal"
                      value={p.valorDoDesconto}
                      onChange={(e) => p.setValorDoDesconto(e.target.value)}
                    />
                  </Campo>
                  <Campo
                    id="desconto-motivo"
                    rotulo={td.motivo}
                    ajuda={td.motivoAjuda}
                    erro={p.erroDoMotivoDoDesconto}
                  >
                    <Input
                      maxLength={120}
                      value={p.motivoDoDesconto}
                      onChange={(e) => p.setMotivoDoDesconto(e.target.value)}
                    />
                  </Campo>
                  <div className="flex justify-end gap-2">
                    <Button variant="outline" onClick={p.fecharDesconto}>
                      {td.cancelar}
                    </Button>
                    <Button
                      variant="secondary"
                      disabled={!p.podeAplicarDesconto}
                      onClick={() => void p.aplicarDesconto()}
                    >
                      {td.aplicar}
                    </Button>
                  </div>
                </div>
              )}
              <div className="flex items-start justify-between gap-3">
                <span className="flex flex-col">
                  <span className="text-sm font-semibold">{t.valorACobrar}</span>
                  <span className="text-xs text-muted-foreground">{t.valorACobrarAjuda}</span>
                </span>
                <span className="text-base font-semibold whitespace-nowrap">{p.valorACobrar}</span>
              </div>
            </div>
            {p.nadaACobrar ? (
              <Aviso>{t.nadaACobrar}</Aviso>
            ) : (
              <>
                <EscolhaDaForma forma={p.forma} aoEscolher={p.escolherForma} legenda={t.forma} />
                <Campo
                  id="gorjeta"
                  rotulo={t.gorjeta}
                  ajuda={p.ajudaDaGorjeta}
                  erro={p.erroDaGorjeta}
                >
                  <Input
                    inputMode="decimal"
                    placeholder="0,00"
                    value={p.gorjeta}
                    onChange={(e) => p.setGorjeta(e.target.value)}
                  />
                </Campo>
                <div className="flex items-center justify-between gap-3 rounded-md bg-muted p-4">
                  <span className="flex flex-col">
                    <span className="text-sm font-semibold">{t.totalRecebido(nomeDaForma)}</span>
                    <span className="text-xs text-muted-foreground">{p.detalheDoTotal}</span>
                  </span>
                  <span className="text-xl font-semibold whitespace-nowrap">{p.totalRecebido}</span>
                </div>
              </>
            )}
          </>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={p.fechar}>
            {t.cancelar}
          </Button>
          <Button disabled={!p.podeRegistrar} onClick={() => void p.registrar()}>
            <Check aria-hidden />
            {p.registrando ? t.registrando : t.registrar(p.totalRecebido, nomeDaForma)}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
