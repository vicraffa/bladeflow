// Ficha do cliente (`/clientes/:id`) ligada aos ViewModels.
import { useParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import type { FichaDoCliente } from '../model/clientes'
import { textos } from '../textos'
import { useDadosDoClienteVM, useFichaVM } from '../viewmodels/useFichaVM'
import {
  BlocoDaAssinatura,
  BlocoDosAtendimentos,
  BlocoDosCiclos,
  BlocoDosDados,
  CabecalhoDaFicha,
  VoltarParaClientes,
} from '../views/Ficha'

function Dados({ ficha }: { ficha: FichaDoCliente }) {
  return <BlocoDosDados vm={useDadosDoClienteVM(ficha)} />
}

export function PaginaDaFicha() {
  const { id } = useParams()
  const vm = useFichaVM(Number(id))
  return (
    <div className="flex flex-col gap-4">
      <VoltarParaClientes />
      {vm.carregando ? (
        <div className="flex flex-col gap-3" aria-busy="true">
          <Skeleton className="h-8 w-72 max-w-full" />
          <Skeleton className="h-40" />
        </div>
      ) : vm.naoEncontrado ? (
        <p className="text-sm text-muted-foreground">{textos.ficha.naoEncontrado}</p>
      ) : vm.erro || !vm.ficha || !vm.cabecalho ? (
        <div className="flex flex-col items-start gap-3">
          <p className="text-sm text-muted-foreground">{textos.ficha.erro}</p>
          <Button variant="outline" onClick={vm.tentarDeNovo}>
            {textos.tentarDeNovo}
          </Button>
        </div>
      ) : (
        <>
          <CabecalhoDaFicha {...vm.cabecalho} />
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            <BlocoDaAssinatura a={vm.assinatura} />
            <Dados
              key={`${vm.ficha.id}-${vm.ficha.nome}-${vm.ficha.observacoes ?? ''}`}
              ficha={vm.ficha}
            />
          </div>
          <BlocoDosAtendimentos h={vm.atendimentos} />
          <BlocoDosCiclos c={vm.ciclos} />
        </>
      )}
    </div>
  )
}
