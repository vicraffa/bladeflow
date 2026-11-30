import { QueryClient } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import type { ReactNode } from 'react'
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router'
import { Providers } from '@/app/providers'
import { criarRotas } from '@/app/rotas'

export function clienteDeTeste() {
  return new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
}

/** Renderiza o painel inteiro (rotas reais) numa URL. */
export function renderizarApp(url: string) {
  const roteador = createMemoryRouter(criarRotas(), { initialEntries: [url] })
  const usuario = userEvent.setup()
  const resultado = render(
    <Providers
      queryClient={clienteDeTeste()}
      irParaLogin={(estado) => void roteador.navigate('/login', { state: estado })}
    >
      <RouterProvider router={roteador} />
    </Providers>,
  )
  return { ...resultado, roteador, usuario }
}

/** Envolve um hook ou componente com QueryClient e roteador em memória. */
export function criarEmbrulho(url = '/') {
  const cliente = clienteDeTeste()
  return function Embrulho({ children }: { children: ReactNode }) {
    return (
      <Providers queryClient={cliente} irParaLogin={() => undefined}>
        <MemoryRouter initialEntries={[url]}>{children}</MemoryRouter>
      </Providers>
    )
  }
}
