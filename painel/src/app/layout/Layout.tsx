import type { ReactNode } from 'react'
import { Navigate, Outlet, useLocation } from 'react-router'
import { temAlgum, telaInicial, type Perfil } from '@/features/sessao/model/perfis'
import { useMe } from '@/features/sessao/model/sessao'
import { useLayoutVM } from './useLayoutVM'
import { CarregandoPainel } from './views/Carregando'
import { LayoutDoPainel } from './views/LayoutDoPainel'

/** Área autenticada: sem sessão, volta ao login guardando o destino. */
export function LayoutProtegido() {
  const vm = useLayoutVM()
  const local = useLocation()
  if (vm.carregando) return <CarregandoPainel />
  if (vm.semSessao) {
    return <Navigate to="/login" replace state={{ de: local.pathname + local.search }} />
  }
  return (
    <LayoutDoPainel vm={vm}>
      <Outlet />
    </LayoutDoPainel>
  )
}

/** Rota restrita a perfis: quem não pode vai para a sua tela inicial (a API protege de fato). */
export function SoPara({ perfis, children }: { perfis: readonly Perfil[]; children: ReactNode }) {
  const me = useMe()
  const dos = me.data?.perfis ?? []
  if (!temAlgum(dos, perfis)) return <Navigate to={telaInicial(dos)} replace />
  return children
}

export function TelaInicial() {
  const me = useMe()
  return <Navigate to={telaInicial(me.data?.perfis ?? [])} replace />
}
