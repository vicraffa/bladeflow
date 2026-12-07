// Menu lateral por perfil (painel-v1.md). Usuário com mais de um perfil vê a união.
import {
  Calendar,
  ChartColumn,
  ClipboardList,
  CreditCard,
  Shield,
  Store,
  TriangleAlert,
  Users,
  type LucideIcon,
} from 'lucide-react'
import { temAlgum, type Perfil } from '@/features/sessao/model/perfis'

export interface ItemDeMenu {
  rotulo: string
  caminho: string
  icone: LucideIcon
  perfis: readonly Perfil[]
  secao: 'principal' | 'gestao'
  /** Pendências: soma das três abas; sem pendência, sem contador. */
  contador?: number
}

const RECEPCAO = ['ADMIN', 'ATENDENTE'] as const

export const itensDoMenu: readonly ItemDeMenu[] = [
  { rotulo: 'Agenda', caminho: '/agenda', icone: Calendar, perfis: RECEPCAO, secao: 'principal' },
  {
    rotulo: 'Minha agenda',
    caminho: '/minha-agenda',
    icone: Calendar,
    perfis: ['BARBEIRO'],
    secao: 'principal',
  },
  {
    rotulo: 'Pendências',
    caminho: '/pendencias',
    icone: TriangleAlert,
    perfis: RECEPCAO,
    secao: 'principal',
  },
  { rotulo: 'Clientes', caminho: '/clientes', icone: Users, perfis: RECEPCAO, secao: 'principal' },
  {
    rotulo: 'Assinaturas',
    caminho: '/assinaturas',
    icone: CreditCard,
    perfis: RECEPCAO,
    secao: 'principal',
  },
  {
    rotulo: 'Relatórios',
    caminho: '/relatorios/caixa',
    icone: ChartColumn,
    perfis: RECEPCAO,
    secao: 'principal',
  },
  {
    rotulo: 'Meu faturamento',
    caminho: '/meu-faturamento',
    icone: ChartColumn,
    perfis: ['BARBEIRO'],
    secao: 'principal',
  },
  {
    rotulo: 'Planos',
    caminho: '/planos',
    icone: ClipboardList,
    perfis: ['ADMIN'],
    secao: 'gestao',
  },
  { rotulo: 'Cadastros', caminho: '/cadastros', icone: Store, perfis: ['ADMIN'], secao: 'gestao' },
  { rotulo: 'Equipe', caminho: '/equipe', icone: Shield, perfis: ['ADMIN'], secao: 'gestao' },
]

export function menuDoUsuario(perfis: readonly string[]): ItemDeMenu[] {
  return itensDoMenu.filter((item) => temAlgum(perfis, item.perfis))
}
