import { useSearchParams } from 'react-router'
import { useEdicaoDeServicoVM, useServicosVM, type ServicosVM } from '../viewmodels/servicos'
import { AbasDosCadastros } from '../views/comum'
import { ListaDeServicos, PainelDeServico } from '../views/Servicos'

function PainelConectado({ lista }: { lista: ServicosVM }) {
  const vm = useEdicaoDeServicoVM(lista.servicoEmEdicao, lista.fechar)
  return (
    <PainelDeServico
      aberto={lista.painelAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fechar())}
      vm={vm}
    />
  )
}

export function PaginaDeServicos() {
  const [parametros] = useSearchParams()
  const lista = useServicosVM()
  return (
    <div className="flex flex-col gap-4">
      <AbasDosCadastros unidade={parametros.get('unidade')} />
      <ListaDeServicos vm={lista} />
      <PainelConectado
        key={lista.painelAberto ? `aberto-${lista.servicoEmEdicao?.id ?? 'novo'}` : 'fechado'}
        lista={lista}
      />
    </div>
  )
}
