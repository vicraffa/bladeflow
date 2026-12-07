// Diálogos das ações do ADMIN na assinatura: contratar e renovar (com o pagamento do ciclo),
// cancelar no fim do ciclo e corrigir o pagamento do ciclo (o diálogo do pagamento, só forma e
// gorjeta).
import { Check } from 'lucide-react'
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
import { Selecao } from '@/components/ui/selecao'
import { Skeleton } from '@/components/ui/skeleton'
import { EscolhaDaForma } from '@/features/pagamento/views/DialogoDeRegistrarPagamento'
import { DialogoDeCorrigirPagamento } from '@/features/pagamento/views/DialogosDoPagamento'
import { cn } from '@/lib/utils'
import { textos } from '../textos'
import type { AcoesDaAssinaturaVM } from '../viewmodels/useAcoesDaAssinatura'

function Carregando() {
  return (
    <div className="flex flex-col gap-3" aria-busy="true">
      <Skeleton className="h-5 w-64" />
      <Skeleton className="h-24" />
    </div>
  )
}

function Erro({ aoTentar }: { aoTentar: () => void }) {
  return (
    <div className="flex flex-col items-start gap-3">
      <p className="text-sm text-muted-foreground">{textos.erro}</p>
      <Button variant="outline" onClick={aoTentar}>
        {textos.tentarDeNovo}
      </Button>
    </div>
  )
}

function Unidade({
  unidades,
  unidade,
  aoEscolher,
}: {
  unidades: { id: string; nome: string }[]
  unidade: string
  aoEscolher: (id: string) => void
}) {
  return (
    <Campo id="assinatura-unidade" rotulo={textos.contratar.unidade}>
      <Selecao value={unidade} onChange={(e) => aoEscolher(e.target.value)}>
        <option value="" disabled>
          Escolha a unidade
        </option>
        {unidades.map((u) => (
          <option key={u.id} value={u.id}>
            {u.nome}
          </option>
        ))}
      </Selecao>
    </Campo>
  )
}

export function DialogoDeContratar({ vm }: { vm: AcoesDaAssinaturaVM['contratacao'] }) {
  const t = textos.contratar
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{vm.subtitulo}</DialogDescription>
        </DialogHeader>
        {vm.erro ? (
          <Erro aoTentar={vm.tentarDeNovo} />
        ) : vm.carregando ? (
          <Carregando />
        ) : vm.planos.length === 0 ? (
          <Aviso tipo="atencao">{t.semPlanos}</Aviso>
        ) : (
          <>
            <fieldset className="flex flex-col gap-2">
              <legend className="pb-2 text-sm font-medium">{t.plano}</legend>
              <div role="radiogroup" aria-label={t.plano} className="flex flex-col gap-2">
                {vm.planos.map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    role="radio"
                    aria-checked={p.id === vm.planoId}
                    onClick={() => vm.escolherPlano(p.id)}
                    className={cn(
                      'flex cursor-pointer items-start justify-between gap-3 rounded-md p-4 text-left focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                      p.id === vm.planoId
                        ? 'border-2 border-primary bg-primary-subtle'
                        : 'border border-border',
                    )}
                  >
                    <span className="flex flex-col gap-1">
                      <span className="text-sm font-medium">{p.nome}</span>
                      <span className="text-xs text-muted-foreground">{p.detalhe}</span>
                    </span>
                    <span className="text-sm font-semibold whitespace-nowrap">{p.preco}</span>
                  </button>
                ))}
              </div>
            </fieldset>
            <Unidade unidades={vm.unidades} unidade={vm.unidade} aoEscolher={vm.escolherUnidade} />
            <EscolhaDaForma forma={vm.forma} aoEscolher={vm.escolherForma} legenda={t.forma} />
            <Aviso>{t.comeca}</Aviso>
          </>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={vm.fechar}>
            {t.cancelar}
          </Button>
          <Button disabled={!vm.podeConfirmar} onClick={() => void vm.confirmar()}>
            <Check aria-hidden />
            {vm.salvando ? t.contratando : vm.rotuloDoBotao}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export function DialogoDeRenovar({ vm }: { vm: AcoesDaAssinaturaVM['renovacao'] }) {
  const t = textos.renovar
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{vm.subtitulo}</DialogDescription>
        </DialogHeader>
        {vm.erro ? (
          <Erro aoTentar={vm.tentarDeNovo} />
        ) : vm.carregando ? (
          <Carregando />
        ) : (
          <>
            <Aviso>{vm.inicio}</Aviso>
            <div className="flex items-center justify-between gap-3 rounded-md bg-muted p-4">
              <span className="text-sm font-semibold">{t.preco}</span>
              <span className="text-xl font-semibold whitespace-nowrap">{vm.preco}</span>
            </div>
            <Unidade unidades={vm.unidades} unidade={vm.unidade} aoEscolher={vm.escolherUnidade} />
            <EscolhaDaForma
              forma={vm.forma}
              aoEscolher={vm.escolherForma}
              legenda={textos.contratar.forma}
            />
          </>
        )}
        <DialogFooter>
          <Button variant="outline" onClick={vm.fechar}>
            {textos.contratar.cancelar}
          </Button>
          <Button disabled={!vm.podeConfirmar} onClick={() => void vm.confirmar()}>
            <Check aria-hidden />
            {vm.salvando ? t.renovando : vm.rotuloDoBotao}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

export function DialogoDeCancelar({ vm }: { vm: AcoesDaAssinaturaVM['cancelamento'] }) {
  const t = textos.cancelar
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t.titulo}</DialogTitle>
          <DialogDescription>{vm.subtitulo}</DialogDescription>
        </DialogHeader>
        <Aviso tipo="atencao">{vm.efeito}</Aviso>
        <DialogFooter>
          <Button variant="outline" onClick={vm.fechar}>
            {t.voltar}
          </Button>
          <Button variant="destructive" disabled={vm.salvando} onClick={() => void vm.confirmar()}>
            {vm.salvando ? t.cancelando : t.confirmar}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

/** Todos os diálogos das ações; a página ou a ficha renderiza uma vez. */
export function DialogosDaAssinatura({ acoes }: { acoes: AcoesDaAssinaturaVM }) {
  if (!acoes.ehAdmin) return null
  return (
    <>
      <DialogoDeContratar vm={acoes.contratacao} />
      <DialogoDeRenovar vm={acoes.renovacao} />
      <DialogoDeCancelar vm={acoes.cancelamento} />
      <DialogoDeCorrigirPagamento vm={acoes.correcao} subtitulo={acoes.subtituloDaCorrecao} />
    </>
  )
}
