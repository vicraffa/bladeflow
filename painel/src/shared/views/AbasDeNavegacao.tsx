// Barra de abas de uma tela (ex.: Cadastros, Equipe). Mantém a unidade escolhida na URL entre as abas.
import { NavLink } from 'react-router'
import { cn } from '@/lib/utils'

export interface AbaDeNavegacao {
  rotulo: string
  caminho: string
  /** Só marca a aba quando o caminho é exatamente este (sem casar com as abas filhas). */
  exato?: boolean
}

export function AbasDeNavegacao({
  rotulo,
  abas,
  unidade,
}: {
  rotulo: string
  abas: AbaDeNavegacao[]
  unidade: string | null
}) {
  const sufixo = unidade ? `?unidade=${unidade}` : ''
  return (
    <nav aria-label={rotulo} className="flex gap-6 overflow-x-auto border-b border-border">
      {abas.map((aba) => (
        <NavLink
          key={aba.caminho}
          to={aba.caminho + sufixo}
          end={aba.exato}
          className={({ isActive }) =>
            cn(
              '-mb-px border-b-2 py-2.5 text-sm font-medium whitespace-nowrap focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
              isActive
                ? 'border-primary text-foreground'
                : 'border-transparent text-muted-foreground hover:text-foreground',
            )
          }
        >
          {aba.rotulo}
        </NavLink>
      ))}
    </nav>
  )
}
