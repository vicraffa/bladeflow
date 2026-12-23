import { useRouter } from 'expo-router'
import { useMe, useSair } from '@/features/conta'
import { useMeusProximos } from '../model/agendamento'
import { cartaoDoAgendamento } from './formatos'

export function useInicioVM() {
  const roteador = useRouter()
  const me = useMe()
  const proximos = useMeusProximos()
  const sair = useSair()
  return {
    nome: me.data?.nome ?? '',
    carregando: me.isPending || proximos.isPending,
    erro: me.isError || proximos.isError,
    recarregar: () => {
      void me.refetch()
      void proximos.refetch()
    },
    agendamentos: (proximos.data?.itens ?? []).map(cartaoDoAgendamento),
    agendar: () => roteador.push('/agendar'),
    abrir: (id: number) => roteador.push(`/agendamento/${id}`),
    verHistorico: () => roteador.push('/historico'),
    sair: () => sair.mutate(),
    saindo: sair.isPending,
  }
}

export type InicioVM = ReturnType<typeof useInicioVM>
