import { hojeEmSaoPaulo } from '@bladeflow/dominio'
import { useEffect, useState } from 'react'
import { AppState } from 'react-native'

/** De quanto em quanto tempo a tela aberta confere a hora. */
export const INTERVALO_DA_CONFERENCIA_MS = 60_000

/**
 * O instante atual (ms), atualizado com a tela aberta: na volta do app para a frente (o caso
 * comum, o celular bloqueado por horas) e, com a tela acesa, a cada minuto. Serve para o que a
 * tela decide pela hora, como o dia de hoje e o prazo de cancelamento.
 */
export function useAgora(): number {
  const [agora, setAgora] = useState(Date.now)

  useEffect(() => {
    const conferir = () => setAgora(Date.now())
    const assinatura = AppState.addEventListener('change', (estado) => {
      if (estado === 'active') conferir()
    })
    const intervalo = setInterval(conferir, INTERVALO_DA_CONFERENCIA_MS)
    return () => {
      assinatura.remove()
      clearInterval(intervalo)
    }
  }, [])

  return agora
}

/** O dia de hoje em São Paulo, que acompanha a virada do dia com a tela aberta. */
export function useHojeEmSaoPaulo(): string {
  return hojeEmSaoPaulo(new Date(useAgora()))
}
