import { hojeEmSaoPaulo, somarDias } from '@bladeflow/dominio'
import { act, renderHook } from '@testing-library/react-native'
import { AppState, type AppStateStatus } from 'react-native'
import { INTERVALO_DA_CONFERENCIA_MS, useHojeEmSaoPaulo } from './useHojeEmSaoPaulo'

const UM_DIA_MS = 24 * 60 * 60 * 1000

beforeEach(() => {
  jest.useFakeTimers({ doNotFake: ['nextTick', 'setImmediate', 'queueMicrotask'] })
})
afterEach(() => {
  jest.useRealTimers()
  jest.restoreAllMocks()
})

describe('useHojeEmSaoPaulo', () => {
  it('com a tela acesa, troca de dia na conferência seguinte à virada', async () => {
    const hoje = hojeEmSaoPaulo()
    const { result } = await renderHook(() => useHojeEmSaoPaulo())
    expect(result.current).toBe(hoje)

    await act(async () => {
      jest.setSystemTime(Date.now() + UM_DIA_MS)
      jest.advanceTimersByTime(INTERVALO_DA_CONFERENCIA_MS)
    })
    expect(result.current).toBe(somarDias(hoje, 1))
  })

  it('na volta do app para a frente, confere o dia na hora', async () => {
    let aoMudar: ((estado: AppStateStatus) => void) | undefined
    jest.spyOn(AppState, 'addEventListener').mockImplementation((_tipo, ouvinte) => {
      aoMudar = ouvinte as (estado: AppStateStatus) => void
      return { remove: jest.fn() }
    })
    const hoje = hojeEmSaoPaulo()
    const { result } = await renderHook(() => useHojeEmSaoPaulo())

    jest.setSystemTime(Date.now() + UM_DIA_MS)
    await act(async () => aoMudar?.('background'))
    expect(result.current).toBe(hoje)
    await act(async () => aoMudar?.('active'))
    expect(result.current).toBe(somarDias(hoje, 1))
  })
})
