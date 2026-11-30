import { useParams, useSearchParams } from 'react-router'
import { useDetalheDoBarbeiroVM } from '../viewmodels/barbeiros'
import { AbasDosCadastros } from '../views/comum'
import { DetalheDoBarbeiro } from '../views/Barbeiros'

export function PaginaDoBarbeiro() {
  const { id } = useParams()
  const [parametros] = useSearchParams()
  const unidade = parametros.get('unidade')
  const vm = useDetalheDoBarbeiroVM(Number(id))
  return (
    <div className="flex flex-col gap-4">
      <AbasDosCadastros unidade={unidade} />
      <DetalheDoBarbeiro
        vm={vm}
        linkDaLista={`/cadastros/barbeiros${unidade ? `?unidade=${unidade}` : ''}`}
      />
    </div>
  )
}
