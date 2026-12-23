import { formatarDataPorExtenso, formatarHora, dataCivilEmSaoPaulo } from '@bladeflow/dominio'
import { useRouter } from 'expo-router'
import { useMe, useSair } from '@/features/conta'
import { useMeusProximos } from '../model/agendamento'
import { textos } from '../textos'

const t = textos.inicio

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
    agendamentos: (proximos.data?.itens ?? []).map((a) => ({
      id: a.id ?? 0,
      quando: a.inicio
        ? `${formatarDataPorExtenso(dataCivilEmSaoPaulo(a.inicio))}, ${formatarHora(a.inicio)}`
        : '',
      servicos: (a.itens ?? []).map((i) => i.nome ?? '').join(' e '),
      ondeEComQuem: [a.unidadeNome, a.barbeiroNome ?? t.semBarbeiro].filter(Boolean).join(' · '),
      status: t.status[a.status ?? ''] ?? '',
      aguardando: a.status === 'NAO_ATUALIZADO',
    })),
    agendar: () => roteador.push('/agendar'),
    sair: () => sair.mutate(),
    saindo: sair.isPending,
  }
}

export type InicioVM = ReturnType<typeof useInicioVM>
