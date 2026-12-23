// Rotas do painel (painel-v1.md), em modo biblioteca do React Router (ADR-0019).
import { Navigate, type RouteObject } from 'react-router'
import { PaginaDoBarbeiro } from '@/features/cadastros/paginas/PaginaDoBarbeiro'
import { PaginaDeBarbeiros } from '@/features/cadastros/paginas/PaginaDeBarbeiros'
import { PaginaDeServicos } from '@/features/cadastros/paginas/PaginaDeServicos'
import { PaginaDeUnidades } from '@/features/cadastros/paginas/PaginaDeUnidades'
import { PaginaDaAgenda } from '@/features/agenda/paginas/PaginaDaAgenda'
import { PaginaDeAssinaturas } from '@/features/assinaturas/paginas/PaginaDeAssinaturas'
import { PaginaDaFicha } from '@/features/clientes/paginas/PaginaDaFicha'
import { PaginaDeClientes } from '@/features/clientes/paginas/PaginaDeClientes'
import { PaginaDePendencias } from '@/features/pendencias/paginas/PaginaDePendencias'
import { PaginaDaMinhaAgenda } from '@/features/minha-agenda/paginas/PaginaDaMinhaAgenda'
import { IrParaOCaixa, PaginaDeRelatorios } from '@/features/relatorios/paginas/PaginaDeRelatorios'
import { PaginaDaConta } from '@/features/conta/paginas/PaginaDaConta'
import { PaginaDaEquipe } from '@/features/equipe/paginas/PaginaDaEquipe'
import { PaginaDoMeuFaturamento } from '@/features/meu-faturamento/paginas/PaginaDoMeuFaturamento'
import { PaginaDePlanos } from '@/features/planos/paginas/PaginaDePlanos'
import { PaginaDeLogin, PaginaDeRecuperacao } from '@/features/sessao/paginas'
import type { Perfil } from '@/features/sessao/model/perfis'
import { RedirecionarParaEquipe } from './redirecionamentos'
import { LayoutProtegido, SoPara, TelaInicial } from './layout/Layout'
import { EmBreve } from './layout/views/EmBreve'

const RECEPCAO: readonly Perfil[] = ['ADMIN', 'ATENDENTE']
const ADMIN: readonly Perfil[] = ['ADMIN']
const BARBEIRO: readonly Perfil[] = ['BARBEIRO']
const TODOS: readonly Perfil[] = ['ADMIN', 'ATENDENTE', 'BARBEIRO']

function rota(
  path: string,
  titulo: string,
  perfis: readonly Perfil[],
  elemento: React.ReactNode = <EmBreve />,
  { semUnidade = false, telaCheia = false }: { semUnidade?: boolean; telaCheia?: boolean } = {},
): RouteObject {
  return {
    path,
    handle: { titulo, semUnidade, telaCheia },
    element: <SoPara perfis={perfis}>{elemento}</SoPara>,
  }
}

const rotasDoPainel: RouteObject[] = [
  { index: true, element: <TelaInicial /> },
  rota('agenda', 'Agenda', RECEPCAO, <PaginaDaAgenda />, { telaCheia: true }),
  rota('agenda/:id', 'Agenda', RECEPCAO, <PaginaDaAgenda />, { telaCheia: true }),
  rota('pendencias', 'Pendências', RECEPCAO, <PaginaDePendencias />),
  rota('clientes', 'Clientes', RECEPCAO, <PaginaDeClientes />),
  rota('clientes/:id', 'Clientes', RECEPCAO, <PaginaDaFicha />),
  rota('assinaturas', 'Assinaturas', RECEPCAO, <PaginaDeAssinaturas />),
  { path: 'relatorios', element: <IrParaOCaixa /> },
  rota('relatorios/caixa', 'Relatórios', RECEPCAO, <PaginaDeRelatorios visao="caixa" />),
  rota('relatorios/producao', 'Relatórios', ADMIN, <PaginaDeRelatorios visao="producao" />),
  rota('relatorios/assinaturas', 'Relatórios', ADMIN, <PaginaDeRelatorios visao="assinaturas" />),
  rota('planos', 'Planos', ADMIN, <PaginaDePlanos />),
  { path: 'cadastros', element: <Navigate to="/cadastros/unidades" replace /> },
  rota('cadastros/unidades', 'Cadastros', ADMIN, <PaginaDeUnidades />),
  rota('cadastros/servicos', 'Cadastros', ADMIN, <PaginaDeServicos />),
  { path: 'cadastros/barbeiros', element: <RedirecionarParaEquipe /> },
  { path: 'cadastros/barbeiros/:id', element: <RedirecionarParaEquipe /> },
  rota('equipe', 'Equipe', ADMIN, <PaginaDaEquipe />, { semUnidade: true }),
  rota('equipe/barbeiros', 'Equipe', ADMIN, <PaginaDeBarbeiros />),
  rota('equipe/barbeiros/:id', 'Equipe', ADMIN, <PaginaDoBarbeiro />),
  rota('minha-agenda', 'Minha agenda', BARBEIRO, <PaginaDaMinhaAgenda />),
  rota('meu-faturamento', 'Meu faturamento', BARBEIRO, <PaginaDoMeuFaturamento />),
  rota('conta', 'Conta', TODOS, <PaginaDaConta />, { semUnidade: true }),
]

export function criarRotas(extras: RouteObject[] = []): RouteObject[] {
  return [
    { path: '/login', element: <PaginaDeLogin /> },
    { path: '/recuperar-senha', element: <PaginaDeRecuperacao /> },
    ...extras,
    { path: '/', element: <LayoutProtegido />, children: rotasDoPainel },
    { path: '*', element: <Navigate to="/" replace /> },
  ]
}
