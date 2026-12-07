// Corrigir e anular pagamento (tela 14). Motivo obrigatório nos dois (P28); a correção mostra antes
// (riscado) e depois, e a anulação avisa que nada é apagado.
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
import type { PagamentoDoDetalheVM } from '../viewmodels/usePagamentoDoDetalheVM'
import { MOTIVO_MAXIMO } from '../viewmodels/usePagamentoDoDetalheVM'
import { MOTIVO_DESCONTO_MAXIMO } from '../viewmodels/useRegistrarPagamentoVM'
import { textos } from '../textos'
import { EscolhaDaForma } from './DialogoDeRegistrarPagamento'

export function DialogoDeCorrigirPagamento({
  vm,
  subtitulo,
}: {
  vm: PagamentoDoDetalheVM['correcao']
  subtitulo: string
}) {
  const t = textos.corrigir
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{subtitulo}</DialogDescription>
        </DialogHeader>
        {vm.soFormaEGorjeta && <Aviso>{t.soFormaEGorjeta}</Aviso>}
        <EscolhaDaForma forma={vm.forma} aoEscolher={vm.escolherForma} legenda={t.forma} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo id="corrigir-gorjeta" rotulo={t.gorjeta} erro={vm.erroDaGorjeta}>
            <Input
              inputMode="decimal"
              value={vm.gorjeta}
              onChange={(e) => vm.setGorjeta(e.target.value)}
            />
          </Campo>
          {!vm.soFormaEGorjeta && (
            <Campo id="corrigir-desconto" rotulo={t.desconto} erro={vm.erroDoDesconto}>
              <Input
                inputMode="decimal"
                value={vm.desconto}
                onChange={(e) => vm.setDesconto(e.target.value)}
              />
            </Campo>
          )}
        </div>
        {vm.descontoMuda && (
          <Campo
            id="corrigir-motivo-desconto"
            rotulo={t.motivoDesconto}
            erro={vm.erroDoMotivoDoDesconto}
          >
            <Input
              maxLength={MOTIVO_DESCONTO_MAXIMO}
              value={vm.motivoDesconto}
              onChange={(e) => vm.setMotivoDesconto(e.target.value)}
            />
          </Campo>
        )}
        <Campo id="corrigir-motivo" rotulo={t.motivo} ajuda={t.motivoAjuda}>
          <Input
            maxLength={MOTIVO_MAXIMO}
            value={vm.motivo}
            onChange={(e) => vm.setMotivo(e.target.value)}
          />
        </Campo>
        <div className="flex flex-col gap-1 rounded-md bg-muted p-4 text-sm">
          <span className="text-muted-foreground">
            {t.antes}: <s>{vm.antes}</s>
          </span>
          <span>
            {t.depois}: <span className="font-medium">{vm.depois}</span>
            {vm.descontoMuda && ' · valor recalculado pelo novo desconto'}
          </span>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={vm.fechar}>
            {t.cancelar}
          </Button>
          <Button disabled={!vm.podeSalvar} onClick={() => void vm.salvar()}>
            {vm.salvando ? t.salvando : t.salvar}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export function DialogoDeAnularPagamento({ vm }: { vm: PagamentoDoDetalheVM['anulacao'] }) {
  const t = textos.anular
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{vm.resumo}</DialogDescription>
        </DialogHeader>
        <Aviso tipo="atencao">{t.aviso}</Aviso>
        <Campo id="anular-motivo" rotulo={t.motivo} ajuda={t.motivoAjuda}>
          <Input
            maxLength={MOTIVO_MAXIMO}
            value={vm.motivo}
            onChange={(e) => vm.setMotivo(e.target.value)}
          />
        </Campo>
        <DialogFooter>
          <Button variant="outline" onClick={vm.fechar}>
            {t.cancelar}
          </Button>
          <Button variant="destructive" disabled={!vm.podeAnular} onClick={() => void vm.anular()}>
            {vm.anulando ? t.anulando : t.confirmar}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
