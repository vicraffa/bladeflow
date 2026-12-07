// Detalhe do agendamento (`/agenda/:id`) ligado ao ViewModel: painel lateral, cancelamento e
// correção do "Não atualizado".
import { DialogoDeCorrigirStatus } from '@/features/pendencias/views/Pendencias'
import {
  DialogoDeAnularPagamento,
  DialogoDeCorrigirPagamento,
} from '@/features/pagamento/views/DialogosDoPagamento'
import { RegistrarPagamento } from '@/features/pagamento/views/RegistrarPagamento'
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { textos } from '../textos'
import type { DetalheVM } from '../viewmodels/useDetalheVM'
import { DialogoDeCancelamento, PainelDeDetalhe } from './Paineis'

export function DetalheConectado({ vm }: { vm: DetalheVM }) {
  if (!vm.pronto) {
    return (
      <Sheet open onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
        <SheetContent>
          <SheetHeader>
            <SheetTitle>
              {vm.naoEncontrado
                ? textos.detalheVM.naoEncontrado
                : vm.erro
                  ? textos.detalheVM.erroAoCarregar
                  : ''}
            </SheetTitle>
            <SheetDescription />
          </SheetHeader>
          {vm.erro && (
            <div className="p-6">
              <Button variant="outline" onClick={vm.tentarDeNovo}>
                {textos.tentarDeNovo}
              </Button>
            </div>
          )}
          {vm.carregando && (
            <div className="flex flex-col gap-3 p-6" aria-busy="true">
              <Skeleton className="h-6 w-48" />
              <Skeleton className="h-24" />
              <Skeleton className="h-32" />
            </div>
          )}
        </SheetContent>
      </Sheet>
    )
  }
  return (
    <>
      <PainelDeDetalhe
        aberto
        aoMudarAbertura={(aberto) => (aberto ? undefined : vm.fechar())}
        cliente={vm.cliente}
        status={vm.status}
        subtitulo={vm.subtitulo}
        ajudaDoAtendimento={vm.ajudaDoAtendimento}
        iniciado={vm.iniciado}
        dadosDoCliente={vm.dadosDoCliente}
        itens={vm.itens}
        valorDevido={vm.valorDevido}
        pagamento={vm.pagamento}
        historico={vm.historico}
        aoConcluir={vm.concluir}
        aoNaoCompareceu={vm.naoCompareceu}
        aoCorrigir={vm.corrigir}
        aoCancelar={vm.abrirCancelamento}
        aoRegistrarPagamento={vm.registrarPagamento}
        aoCorrigirPagamento={vm.pagamentoVM.abrirCorrecao}
        aoAnularPagamento={vm.pagamentoVM.abrirAnulacao}
        mudando={vm.mudando}
      />
      {vm.registroAberto && (
        <RegistrarPagamento agendamentoId={vm.id} aoFechar={vm.fecharRegistro} />
      )}
      <DialogoDeCorrigirPagamento
        vm={vm.pagamentoVM.correcao}
        subtitulo={vm.cancelamento.subtitulo}
      />
      <DialogoDeAnularPagamento vm={vm.pagamentoVM.anulacao} />
      <DialogoDeCancelamento
        aberto={vm.cancelamento.aberto}
        aoMudarAbertura={(aberto) => (aberto ? undefined : vm.cancelamento.fechar())}
        subtitulo={vm.cancelamento.subtitulo}
        motivo={vm.cancelamento.motivo}
        aoEscolherMotivo={vm.cancelamento.escolherMotivo}
        avisoDeCredito={vm.cancelamento.avisoDeCredito}
        foraDoPrazo={vm.cancelamento.foraDoPrazo}
        podeDevolverMesmoAssim={vm.cancelamento.podeDevolverMesmoAssim}
        devolverMesmoAssim={vm.cancelamento.devolverMesmoAssim}
        aoDevolverMesmoAssim={vm.cancelamento.setDevolverMesmoAssim}
        cancelando={vm.cancelamento.cancelando}
        aoConfirmar={() => void vm.cancelamento.confirmar()}
      />
      <DialogoDeCorrigirStatus
        aberto={vm.correcao.aberto}
        aoMudarAbertura={(aberto) => (aberto ? undefined : vm.correcao.fechar())}
        subtitulo={vm.correcao.subtitulo}
        opcoes={vm.correcao.opcoes}
        selecionada={vm.correcao.selecionada}
        aoEscolher={vm.correcao.escolher}
        salvando={vm.correcao.salvando}
        aoSalvar={() => void vm.correcao.salvar()}
        podeDevolverMesmoAssim={vm.correcao.podeDevolverMesmoAssim}
        devolverMesmoAssim={vm.correcao.devolverMesmoAssim}
        aoDevolverMesmoAssim={vm.correcao.setDevolverMesmoAssim}
      />
    </>
  )
}
