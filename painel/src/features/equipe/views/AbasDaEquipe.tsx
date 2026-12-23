import { AbasDeNavegacao } from '@/shared/views/AbasDeNavegacao'
import { textos } from '../textos'

/** Abas da Equipe: Usuários (`/equipe`) e Barbeiros (`/equipe/barbeiros`). */
export function AbasDaEquipe({ unidade }: { unidade: string | null }) {
  return (
    <AbasDeNavegacao
      rotulo={textos.titulo}
      unidade={unidade}
      abas={[
        { rotulo: textos.abas.usuarios, caminho: '/equipe', exato: true },
        { rotulo: textos.abas.barbeiros, caminho: '/equipe/barbeiros' },
      ]}
    />
  )
}
