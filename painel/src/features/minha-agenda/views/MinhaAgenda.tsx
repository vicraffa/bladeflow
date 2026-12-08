// Minha agenda do barbeiro, só apresentação: a lista do dia da Agenda (sem ações), o aviso de dia
// sem expediente e o detalhe só leitura.
import { Button } from '@/components/ui/button'
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import { Skeleton } from '@/components/ui/skeleton'
import { textos as textosDaAgenda } from '@/features/agenda/textos'
import { ListaDoDia } from '@/features/agenda/views/ListaDoDia'
import { PainelDeDetalhe } from '@/features/agenda/views/Paineis'
import { textos } from '../textos'
import type { MinhaAgendaVM, useMeuDetalheVM } from '../viewmodels/useMinhaAgendaVM'

export function MinhaAgenda({ vm }: { vm: MinhaAgendaVM }) {
  return (
    <div className="mx-auto flex w-full max-w-xl flex-col gap-3">
      {!vm.ehHoje && (
        <Button variant="link" className="self-center" onClick={vm.irParaHoje}>
          {textos.hoje}
        </Button>
      )}
      {vm.carregando ? (
        <div className="flex flex-col gap-2" aria-busy="true">
          <Skeleton className="h-10" />
          <Skeleton className="h-20" />
          <Skeleton className="h-20" />
        </div>
      ) : vm.erro ? (
        <div className="flex flex-col items-center gap-3 py-10 text-center">
          <p className="text-sm text-muted-foreground">{textos.erro}</p>
          <Button variant="outline" onClick={vm.tentarDeNovo}>
            {textos.tentarDeNovo}
          </Button>
        </div>
      ) : (
        <>
          <ListaDoDia
            data={vm.titulo}
            resumo={vm.resumo}
            barbeiros={[]}
            barbeiroSelecionado=""
            aoEscolherBarbeiro={() => undefined}
            itens={vm.semExpediente ? [] : vm.itens}
            aoDiaAnterior={vm.diaAnterior}
            aoProximoDia={vm.proximoDia}
            aoAbrir={vm.abrir}
          />
          {vm.semExpediente && (
            <div className="-mt-16 flex flex-col items-center gap-1 rounded-md border border-dashed border-input p-6 text-center">
              <p className="text-sm font-medium">{textos.semExpediente}</p>
              <p className="text-xs text-muted-foreground">{textos.semExpedienteDetalhe}</p>
            </div>
          )}
        </>
      )}
    </div>
  )
}

export function MeuDetalhe({
  vm,
  aoFechar,
}: {
  vm: ReturnType<typeof useMeuDetalheVM>
  aoFechar: () => void
}) {
  const mudar = (aberto: boolean) => (aberto ? undefined : aoFechar())
  if (!vm.detalhe) {
    return (
      <Sheet open onOpenChange={mudar}>
        <SheetContent>
          <SheetHeader>
            <SheetTitle>
              {vm.naoEncontrado
                ? textosDaAgenda.detalheVM.naoEncontrado
                : vm.erro
                  ? textosDaAgenda.detalheVM.erroAoCarregar
                  : ''}
            </SheetTitle>
            <SheetDescription />
          </SheetHeader>
          {vm.carregando && (
            <div className="flex flex-col gap-3 p-6" aria-busy="true">
              <Skeleton className="h-6 w-48" />
              <Skeleton className="h-24" />
            </div>
          )}
        </SheetContent>
      </Sheet>
    )
  }
  return <PainelDeDetalhe aberto aoMudarAbertura={mudar} {...vm.detalhe} />
}
