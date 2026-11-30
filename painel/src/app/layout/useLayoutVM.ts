import { useEffect, useMemo, useState } from 'react'
import { useMatches, useNavigate, useSearchParams } from 'react-router'
import { useUnidades } from '@/features/cadastros/model/cadastros'
import { rotuloDosPerfis } from '@/features/sessao/model/perfis'
import { iniciais } from '@/lib/iniciais'
import { useMe, useSair } from '@/features/sessao/model/sessao'
import { lembrarUnidade, lerUnidadeLembrada } from '@/lib/unidadeLembrada'
import { menuDoUsuario } from '../menu'

export const PARAMETRO_UNIDADE = 'unidade'

interface HandleComTitulo {
  titulo?: string
}

export function useLayoutVM() {
  const me = useMe()
  const unidades = useUnidades()
  const sair = useSair()
  const navegar = useNavigate()
  const matches = useMatches()
  const [parametros, setParametros] = useSearchParams()
  const [gavetaAberta, setGavetaAberta] = useState(false)

  const perfis = useMemo(() => me.data?.perfis ?? [], [me.data])
  const itens = useMemo(() => menuDoUsuario(perfis), [perfis])
  const unidadeId = parametros.get(PARAMETRO_UNIDADE)
  const listaDeUnidades = useMemo(
    () => (unidades.data ?? []).map((u) => ({ id: String(u.id), nome: u.nome ?? '' })),
    [unidades.data],
  )

  // Unidade lembrada no aparelho volta para a URL ao abrir o painel sem ela.
  useEffect(() => {
    if (unidadeId || !unidades.data) return
    const lembrada = lerUnidadeLembrada()
    if (lembrada && listaDeUnidades.some((u) => u.id === lembrada)) {
      setParametros(
        (atual) => {
          const novos = new URLSearchParams(atual)
          novos.set(PARAMETRO_UNIDADE, lembrada)
          return novos
        },
        { replace: true },
      )
    }
  }, [unidadeId, unidades.data, listaDeUnidades, setParametros])

  const titulo =
    [...matches]
      .reverse()
      .map((m) => (m.handle as HandleComTitulo | undefined)?.titulo)
      .find(Boolean) ?? ''

  return {
    carregando: me.isPending,
    semSessao: me.isError,
    nome: me.data?.nome ?? '',
    iniciais: iniciais(me.data?.nome ?? ''),
    perfis: rotuloDosPerfis(perfis),
    itens,
    titulo,
    unidades: listaDeUnidades,
    unidadeId: unidadeId ?? '',
    selecionarUnidade: (id: string) => {
      lembrarUnidade(id || null)
      setParametros((atual) => {
        const novos = new URLSearchParams(atual)
        if (id) novos.set(PARAMETRO_UNIDADE, id)
        else novos.delete(PARAMETRO_UNIDADE)
        return novos
      })
    },
    /** Link do menu que preserva a unidade escolhida. */
    destino: (caminho: string) =>
      unidadeId ? `${caminho}?${PARAMETRO_UNIDADE}=${unidadeId}` : caminho,
    gavetaAberta,
    setGavetaAberta,
    saindo: sair.isPending,
    sair: () =>
      sair.mutate(undefined, {
        onSettled: () => navegar('/login', { replace: true }),
      }),
  }
}

export type LayoutVM = ReturnType<typeof useLayoutVM>
