// Assinaturas (`/assinaturas`) ligada ao ViewModel.
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { textos } from '../textos'
import { useAssinaturasVM } from '../viewmodels/useAssinaturasVM'
import { AbasDeAssinaturas, TabelaDeAssinaturas } from '../views/Assinaturas'
import { DialogosDaAssinatura } from '../views/Dialogos'

export function PaginaDeAssinaturas() {
  const vm = useAssinaturasVM()
  return (
    <div className="flex flex-col gap-6">
      <AbasDeAssinaturas abas={vm.abas} ativa={vm.aba} aoEscolher={vm.escolherAba} />
      <p className="text-sm text-muted-foreground">{vm.explicacao}</p>
      {!vm.ehAdmin && <Aviso>{textos.soLeitura}</Aviso>}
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
        <TabelaDeAssinaturas
          linhas={vm.linhas}
          comAcoes={vm.ehAdmin}
          aoRenovar={vm.renovar}
          aoCancelar={vm.cancelar}
          aoDesfazer={vm.desfazer}
          desfazendo={vm.acoes.desfazendo}
        />
      )}
      <DialogosDaAssinatura acoes={vm.acoes} />
    </div>
  )
}
