import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter, RouterProvider, type RouteObject } from 'react-router'
import { Providers } from './app/providers'
import { criarRotas } from './app/rotas'
import './index.css'

// A prévia dos componentes (/_previa) só existe em desenvolvimento: o import dinâmico fica atrás
// de import.meta.env.DEV e sai do build de produção.
const extras: RouteObject[] = import.meta.env.DEV
  ? [
      {
        path: '/_previa',
        lazy: async () => {
          const { PaginaDePrevia } = await import('./features/previa/PaginaDePrevia')
          return { Component: PaginaDePrevia }
        },
      },
    ]
  : []

const roteador = createBrowserRouter(criarRotas(extras))

const raiz = document.getElementById('root')
if (!raiz) throw new Error('elemento #root ausente')

createRoot(raiz).render(
  <StrictMode>
    <Providers irParaLogin={(estado) => void roteador.navigate('/login', { state: estado })}>
      <RouterProvider router={roteador} />
    </Providers>
  </StrictMode>,
)
