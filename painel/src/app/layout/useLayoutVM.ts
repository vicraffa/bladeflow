import { useEffect, useMemo, useState } from 'react'
import { useMatches, useNavigate, useSearchParams } from 'react-router'
import { rotuloDosPerfis } from '@/features/sessao/model/perfis'
import { iniciais } from '@/lib/iniciais'
import { lembrarUnidade, lerUnidadeLembrada } from '@/lib/unidadeLembrada'
import { useContagemDePendencias } from '@/features/pendencias/model/pendencias'
import { useUnidades } from '@/shared/model/catalogo'
import { useMe, useSair } from '@/shared/model/sessao'
import { menuDoUsuario } from '../menu'

export const PARAMETRO_UNIDADE = 'unidade'

interface HandleComTitulo {
  titulo?: string
  /** Tela que não depende da unidade (ex.: Equipe): sem o seletor no topo. */
  semUnidade?: boolean
  /** Tela da agenda: a página não rola; só a área da agenda rola. */
  telaCheia?: boolean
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
  const unidadeDoMenu = Number(parametros.get(PARAMETRO_UNIDADE)) || null
  const vePendencias = perfis.includes('ADMIN') || perfis.includes('ATENDENTE')
  // Contador do menu: a soma das três abas, na unidade escolhida (painel-v1.md).
  const contagem = useContagemDePendencias(unidadeDoMenu, vePendencias)
  const total = contagem.data?.total ?? 0
  const itens = useMemo(
    () =>
      menuDoUsuario(perfis).map((i) =>
        i.caminho === '/pendencias' && total > 0 ? { ...i, contador: total } : i,
      ),
    [perfis, total],
  )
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

  const semUnidade = matches.some((m) => (m.handle as HandleComTitulo | undefined)?.semUnidade)
  const telaCheia = matches.some((m) => (m.handle as HandleComTitulo | undefined)?.telaCheia)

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
    telaCheia,
    unidades: listaDeUnidades,
    /** Só a recepção filtra por unidade; o barbeiro vê a própria agenda; a Equipe não tem unidade. */
    mostraUnidade: vePendencias && !semUnidade,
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
