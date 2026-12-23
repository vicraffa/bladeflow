import { formatarTelefone } from '@bladeflow/dominio'
import { useMe, useSair } from '../model/conta'

export function useInicioVM() {
  const me = useMe()
  const sair = useSair()
  return {
    nome: me.data?.nome ?? '',
    telefone: me.data?.telefone ? formatarTelefone(me.data.telefone) : '',
    carregando: me.isPending,
    erro: me.isError,
    recarregar: () => void me.refetch(),
    sair: () => sair.mutate(),
    saindo: sair.isPending,
  }
}

export type InicioVM = ReturnType<typeof useInicioVM>
