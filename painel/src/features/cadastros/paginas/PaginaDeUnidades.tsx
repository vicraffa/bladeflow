// Liga os ViewModels das Unidades às Views (ADR-0020).
import { useSearchParams } from 'react-router'
import { useEdicaoDeUnidadeVM, useUnidadesVM, type UnidadesVM } from '../viewmodels/unidades'
import { AbasDosCadastros } from '../views/comum'
import { ListaDeUnidades, PainelDeUnidade } from '../views/Unidades'

function PainelConectado({ lista }: { lista: UnidadesVM }) {
  const vm = useEdicaoDeUnidadeVM(lista.unidadeIdEmEdicao, lista.passarParaEdicao, lista.fechar)
  return (
    <PainelDeUnidade
      aberto={lista.painelAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fechar())}
      vm={vm}
    />
  )
}

export function PaginaDeUnidades() {
  const [parametros] = useSearchParams()
  const lista = useUnidadesVM()
  return (
    <div className="flex flex-col gap-4">
      <AbasDosCadastros unidade={parametros.get('unidade')} />
      <ListaDeUnidades vm={lista} />
      <PainelConectado
        key={lista.painelAberto ? `aberto-${lista.unidadeIdEmEdicao ?? 'nova'}` : 'fechado'}
        lista={lista}
      />
    </div>
  )
}
