import { useSearchParams } from 'react-router'
import { useUnidades } from '@/features/cadastros/model/cadastros'

/**
 * Unidade da agenda a partir da URL. Sem unidade ("Todas as unidades"): com uma unidade só, usa
 * ela; com mais, pede a escolha (a agenda é de uma unidade; mostrar a primeira esconderia as outras).
 */
export function useUnidadeDaAgenda() {
  const [parametros] = useSearchParams()
  const unidades = useUnidades()
  const unidadeDaUrl = Number(parametros.get('unidade'))
  const lista = unidades.data ?? []
  const unidade =
    lista.find((u) => u.id === unidadeDaUrl) ?? (lista.length === 1 ? lista[0] : null) ?? null
  return {
    unidadeId: unidade?.id ?? null,
    nomeDaUnidade: unidade?.nome ?? '',
    semUnidade: unidades.isSuccess && lista.length === 0,
    escolhaAUnidade: unidades.isSuccess && lista.length > 1 && unidade == null,
    carregandoUnidades: unidades.isPending,
  }
}
