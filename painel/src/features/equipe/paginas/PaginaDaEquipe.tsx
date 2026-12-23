// Equipe (`/equipe`, só ADMIN) ligada aos ViewModels. Cada painel monta com `key` para recomeçar.
import { useSearchParams } from 'react-router'
import {
  useEdicaoDeUsuarioVM,
  useEquipeVM,
  useNovoUsuarioVM,
  type EquipeVM,
} from '../viewmodels/equipe'
import type { UsuarioDaEquipe } from '../model/equipe'
import { AbasDaEquipe } from '../views/AbasDaEquipe'
import { ListaDaEquipe, PainelDeNovoUsuario, PainelDeUsuario } from '../views/Equipe'

function NovoConectado({ lista }: { lista: EquipeVM }) {
  const vm = useNovoUsuarioVM(lista.fechar)
  return (
    <PainelDeNovoUsuario
      aberto={lista.painelAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fechar())}
      vm={vm}
    />
  )
}

function EdicaoConectada({ lista, usuario }: { lista: EquipeVM; usuario: UsuarioDaEquipe }) {
  const vm = useEdicaoDeUsuarioVM(usuario, lista.fechar)
  return (
    <PainelDeUsuario
      aberto={lista.painelAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fechar())}
      vm={vm}
    />
  )
}

export function PaginaDaEquipe() {
  const [parametros] = useSearchParams()
  const lista = useEquipeVM()
  const usuario = lista.usuarioEmEdicao
  const chave = lista.painelAberto ? `aberto-${usuario?.id ?? 'novo'}` : 'fechado'
  return (
    <div className="flex flex-col gap-4">
      <AbasDaEquipe unidade={parametros.get('unidade')} />
      <ListaDaEquipe vm={lista} />
      {usuario ? (
        <EdicaoConectada key={chave} lista={lista} usuario={usuario} />
      ) : (
        <NovoConectado key={chave} lista={lista} />
      )}
    </div>
  )
}
