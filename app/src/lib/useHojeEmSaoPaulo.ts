import { hojeEmSaoPaulo } from '@bladeflow/dominio'
import { useEffect, useState } from 'react'
import { AppState } from 'react-native'

/** De quanto em quanto tempo a tela aberta confere se o dia virou. */
export const INTERVALO_DA_CONFERENCIA_MS = 60_000

/**
 * O dia de hoje em São Paulo, atualizado quando o dia vira com a tela aberta: na volta do app
 * para a frente (o caso comum, o celular bloqueado de um dia para o outro) e, com a tela acesa,
 * a cada minuto.
 */
export function useHojeEmSaoPaulo(): string {
  const [hoje, setHoje] = useState(hojeEmSaoPaulo)

  useEffect(() => {
    const conferir = () => setHoje(hojeEmSaoPaulo())
    const assinatura = AppState.addEventListener('change', (estado) => {
      if (estado === 'active') conferir()
    })
    const intervalo = setInterval(conferir, INTERVALO_DA_CONFERENCIA_MS)
    return () => {
      assinatura.remove()
      clearInterval(intervalo)
    }
  }, [])

  return hoje
}
