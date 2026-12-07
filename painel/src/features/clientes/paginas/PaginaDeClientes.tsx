// Clientes (`/clientes`) ligada ao ViewModel.
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Paginacao } from '@/features/pendencias/views/Pendencias'
import { textos } from '../textos'
import { useClientesVM } from '../viewmodels/useClientesVM'
import { BarraDeClientes, TabelaDeClientes } from '../views/Clientes'

export function PaginaDeClientes() {
  const vm = useClientesVM()
  return (
    <div className="flex flex-col gap-6">
      <BarraDeClientes
        texto={vm.texto}
        aoDigitar={vm.setTexto}
        ajuda={vm.ajudaDaBusca}
        filtro={vm.filtro}
        filtros={vm.filtros}
        aoFiltrar={vm.escolherFiltro}
        total={vm.carregando || vm.erro ? undefined : vm.total}
      />
      {vm.carregando ? (
        <div className="flex flex-col gap-3" aria-busy="true">
          <Skeleton className="h-5 w-96 max-w-full" />
          <Skeleton className="h-40" />
        </div>
      ) : vm.erro ? (
        <div className="flex flex-col items-start gap-3">
          <p className="text-sm text-muted-foreground">{textos.erro}</p>
          <Button variant="outline" onClick={vm.tentarDeNovo}>
            {textos.tentarDeNovo}
          </Button>
        </div>
      ) : vm.linhas.length === 0 ? (
        <p className="py-8 text-center text-sm text-muted-foreground">{vm.vazio}</p>
      ) : (
        <>
          <TabelaDeClientes linhas={vm.linhas} />
          {vm.paginacao.visivel && (
            <Paginacao
              texto={vm.paginacao.texto}
              aoAnterior={vm.paginacao.anterior}
              aoProxima={vm.paginacao.proxima}
            />
          )}
        </>
      )}
    </div>
  )
}
