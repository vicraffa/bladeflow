import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { useEffect, useState, type ReactNode } from 'react'
import { Toaster } from '@/components/ui/sonner'
import { sessaoKeys } from '@/features/sessao/model/sessao'
import { aoEncerrarSessao } from '@/lib/sessao'
import { criarQueryClient } from './queryClient'

interface ProvidersProps {
  children: ReactNode
  queryClient?: QueryClient
  /** Para onde ir quando a renovação falha (o roteador do app). */
  irParaLogin: (estado: { de: string; sessaoEncerrada: boolean }) => void
}

export function Providers({ children, queryClient, irParaLogin }: ProvidersProps) {
  const [cliente] = useState(() => queryClient ?? criarQueryClient())

  useEffect(
    () =>
      aoEncerrarSessao(() => {
        const tinhaSessao = cliente.getQueryData(sessaoKeys.me) !== undefined
        cliente.clear()
        if (location.pathname !== '/login') {
          irParaLogin({ de: location.pathname + location.search, sessaoEncerrada: tinhaSessao })
        }
      }),
    [cliente, irParaLogin],
  )

  return (
    <QueryClientProvider client={cliente}>
      {children}
      <Toaster />
    </QueryClientProvider>
  )
}
