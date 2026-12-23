import { useRouter } from 'expo-router'
import { useMeuHistorico } from '../model/agendamento'
import { cartaoDoAgendamento } from './formatos'

/** Agendamentos anteriores, do mais recente para o mais antigo, de página em página. */
export function useHistoricoVM() {
  const roteador = useRouter()
  const historico = useMeuHistorico()
  return {
    carregando: historico.isPending,
    erro: historico.isError,
    recarregar: () => void historico.refetch(),
    agendamentos: (historico.data?.pages ?? []).flatMap((p) =>
      (p.itens ?? []).map(cartaoDoAgendamento),
    ),
    temMais: historico.hasNextPage,
    carregandoMais: historico.isFetchingNextPage,
    carregarMais: () => void historico.fetchNextPage(),
    abrir: (id: number) => roteador.push(`/agendamento/${id}`),
    voltar: () => (roteador.canGoBack() ? roteador.back() : roteador.replace('/')),
  }
}

export type HistoricoVM = ReturnType<typeof useHistoricoVM>
