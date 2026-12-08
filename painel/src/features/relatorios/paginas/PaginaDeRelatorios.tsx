// Relatórios (`/relatorios/caixa|producao|assinaturas`) ligados aos ViewModels. A atendente vê só o
import { Navigate, useLocation } from 'react-router'
// caixa (P27); período e unidade ficam na URL e passam de uma aba para outra.
import { textos } from '../textos'
import type { Visao } from '../model/relatorios'
import { useFiltroDoRelatorio } from '../viewmodels/periodo'
import {
  useAbasDosRelatorios,
  useAssinaturasVM,
  useCaixaVM,
  useProducaoVM,
} from '../viewmodels/visoes'
import { AbasDosRelatorios, BarraDoPeriodo } from '../views/comum'
import { VisaoDaProducao, VisaoDasAssinaturas, VisaoDoCaixa } from '../views/Visoes'

function Caixa({ periodo }: { periodo: ReturnType<typeof useFiltroDoRelatorio> }) {
  const vm = useCaixaVM(periodo.filtro)
  return (
    <>
      <BarraDoPeriodo vm={periodo} csv={vm.csv} ajuda={textos.caixa.ajuda} />
      <VisaoDoCaixa vm={vm} />
    </>
  )
}

function Producao({ periodo }: { periodo: ReturnType<typeof useFiltroDoRelatorio> }) {
  const vm = useProducaoVM(periodo.filtro)
  return (
    <>
      <BarraDoPeriodo vm={periodo} csv={vm.csv} ajuda={textos.producao.ajuda} />
      <VisaoDaProducao vm={vm} />
    </>
  )
}

function Assinaturas({ periodo }: { periodo: ReturnType<typeof useFiltroDoRelatorio> }) {
  const vm = useAssinaturasVM(periodo.filtro)
  return (
    <>
      <BarraDoPeriodo vm={periodo} csv={vm.csv} ajuda={textos.assinaturas.ajuda} />
      <VisaoDasAssinaturas vm={vm} />
    </>
  )
}

export function PaginaDeRelatorios({ visao }: { visao: Visao }) {
  const periodo = useFiltroDoRelatorio()
  const abas = useAbasDosRelatorios()
  return (
    <div className="flex flex-col gap-4">
      <AbasDosRelatorios abas={abas} busca={periodo.busca} />
      {visao === 'caixa' && <Caixa periodo={periodo} />}
      {visao === 'producao' && <Producao periodo={periodo} />}
      {visao === 'assinaturas' && <Assinaturas periodo={periodo} />}
    </div>
  )
}

/** `/relatorios` abre o caixa, mantendo a unidade e o período da URL. */
export function IrParaOCaixa() {
  const { search } = useLocation()
  return <Navigate to={`/relatorios/caixa${search}`} replace />
}
