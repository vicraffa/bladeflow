import { useSearchParams } from 'react-router'
import { useBarbeirosVM, useNovoBarbeiroVM, type BarbeirosVM } from '../viewmodels/barbeiros'
import { AbasDosCadastros } from '../views/comum'
import { ListaDeBarbeiros, PainelDeNovoBarbeiro } from '../views/Barbeiros'

function PainelConectado({ lista }: { lista: BarbeirosVM }) {
  const vm = useNovoBarbeiroVM(lista.unidadeDaUrl)
  const sufixo = lista.unidadeDaUrl ? `?unidade=${lista.unidadeDaUrl}` : ''
  return (
    <PainelDeNovoBarbeiro
      aberto={lista.novoAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fecharNovo())}
      linkDoCriado={vm.criado ? `/cadastros/barbeiros/${vm.criado.id}${sufixo}` : null}
      vm={vm}
    />
  )
}

export function PaginaDeBarbeiros() {
  const [parametros] = useSearchParams()
  const lista = useBarbeirosVM()
  return (
    <div className="flex flex-col gap-4">
      <AbasDosCadastros unidade={parametros.get('unidade')} />
      <ListaDeBarbeiros vm={lista} />
      <PainelConectado key={lista.novoAberto ? 'aberto' : 'fechado'} lista={lista} />
    </div>
  )
}
