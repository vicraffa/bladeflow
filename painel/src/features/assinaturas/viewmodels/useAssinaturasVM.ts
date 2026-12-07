// Assinaturas (`/assinaturas`): abas Ativas e Vencendo na semana, na URL. A atendente vê tudo sem
// os botões; o ADMIN renova, cancela e desfaz pela linha.
import { useSearchParams } from 'react-router'
import { formatarData } from '@bladeflow/dominio'
import { useAssinaturas, type Assinatura, type FiltroDaLista } from '../model/assinaturas'
import { textos } from '../textos'
import { acoesPossiveis, useAcoesDaAssinatura } from './useAcoesDaAssinatura'

export const ABAS: readonly FiltroDaLista[] = ['ATIVAS', 'VENCENDO']

export function linhaDaAssinatura(a: Assinatura) {
  const atual = a.cicloAtual
  const podem = acoesPossiveis(a)
  return {
    id: String(a.id),
    cliente: a.clienteNome ?? '',
    linkDoCliente: `/clientes/${a.clienteId}`,
    plano: a.planoNome ?? '',
    ciclo: atual
      ? textos.ciclo(
          atual.numero ?? 0,
          formatarData(atual.inicio ?? ''),
          formatarData(atual.validoAte ?? ''),
        )
      : '',
    situacao: textos.situacao(a.situacao, a.cicloFuturo?.numero ?? null),
    destaque: a.situacao === 'VENCE_HOJE' || a.situacao === 'VENCE_AMANHA',
    ...podem,
  }
}

export function useAssinaturasVM() {
  const [parametros, setParametros] = useSearchParams()
  const daUrl = (parametros.get('filtro') ?? '').toUpperCase()
  const aba: FiltroDaLista = (ABAS as readonly string[]).includes(daUrl)
    ? (daUrl as FiltroDaLista)
    : 'ATIVAS'
  const consulta = useAssinaturas(aba)
  const acoes = useAcoesDaAssinatura()
  const lista = consulta.data ?? []

  return {
    aba,
    abas: ABAS.map((id) => ({ id, rotulo: textos.abas[id] })),
    escolherAba: (id: string) =>
      setParametros((atual) => {
        const p = new URLSearchParams(atual)
        p.set('filtro', id.toLowerCase())
        return p
      }),
    explicacao: textos.explicacao[aba],
    carregando: consulta.isPending,
    erro: consulta.isError,
    tentarDeNovo: () => void consulta.refetch(),
    vazio: textos.vazio[aba],
    ehAdmin: acoes.ehAdmin,
    linhas: lista.map(linhaDaAssinatura),
    renovar: (id: string) => {
      const a = lista.find((x) => String(x.id) === id)
      const ultimo = a?.cicloFuturo ?? a?.cicloAtual
      if (a && ultimo) acoes.abrirRenovacao(a, ultimo)
    },
    cancelar: (id: string) => {
      const a = lista.find((x) => String(x.id) === id)
      if (a) acoes.abrirCancelamento(a)
    },
    desfazer: (id: string) => void acoes.desfazer(Number(id)),
    acoes,
  }
}

export type AssinaturasVM = ReturnType<typeof useAssinaturasVM>
