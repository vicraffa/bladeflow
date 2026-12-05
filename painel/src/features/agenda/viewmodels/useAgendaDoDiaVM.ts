import { useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { formatarDataPorExtenso, hojeEmSaoPaulo, minutosDoDiaEmSaoPaulo } from '@bladeflow/dominio'
import { useUnidades } from '@/features/cadastros/model/cadastros'
import { paraHora } from '../grade'
import { useAgendaDoDia, useGradeDoDia } from '../model/agenda'
import {
  itensDaLista,
  limitesDaGrade,
  minimoParaAgendar,
  montarColunas,
  paraCartao,
  somarDias,
} from '../model/montagem'
import { textos } from '../textos'

const DATA = /^\d{4}-\d{2}-\d{2}$/

/** Hora atual que muda a cada minuto (para a linha da hora atual). */
function useAgora(): Date {
  const [agora, setAgora] = useState(() => new Date())
  useEffect(() => {
    const id = setInterval(() => setAgora(new Date()), 60_000)
    return () => clearInterval(id)
  }, [])
  return agora
}

export interface PedidoDeNovo {
  encaixe: boolean
  barbeiroId?: string
  hora?: string
}

export function useAgendaDoDiaVM() {
  const [parametros, setParametros] = useSearchParams()
  const navegar = useNavigate()
  const unidades = useUnidades()
  const agora = useAgora()
  const hoje = hojeEmSaoPaulo(agora)

  const daUrl = parametros.get('data')
  const data = daUrl && DATA.test(daUrl) ? daUrl : hoje
  const unidadeDaUrl = Number(parametros.get('unidade'))
  // Sem unidade na URL ("Todas as unidades"): com uma unidade só, usa ela; com mais, pede a escolha
  // (a grade é de uma unidade; mostrar a primeira esconderia as outras).
  const lista = unidades.data ?? []
  const unidade =
    lista.find((u) => u.id === unidadeDaUrl) ?? (lista.length === 1 ? lista[0] : null) ?? null
  const unidadeId = unidade?.id ?? null

  const grade = useGradeDoDia(unidadeId, data)
  const dia = useAgendaDoDia(unidadeId, data)
  const [novo, setNovo] = useState<PedidoDeNovo | null>(null)

  const ehHoje = data === hoje
  const horaAgora = ehHoje ? paraHora(minutosDoDiaEmSaoPaulo(agora)) : null

  const { colunas, limites } = useMemo(() => {
    const agendamentos = dia.data ?? []
    const limites = limitesDaGrade(
      grade.data,
      agendamentos.map((a) => paraCartao(a, data)),
    )
    return {
      limites,
      colunas: montarColunas(grade.data, agendamentos, data, limites, {
        semBarbeiro: textos.status.SEM_BARBEIRO,
        foraDaUnidade: textos.foraDaUnidade,
        semExpediente: textos.semExpediente,
      }),
    }
  }, [grade.data, dia.data, data])

  const barbeiroDaUrl = parametros.get('barbeiro')
  const selecionada = colunas.find((c) => c.barbeiroId === barbeiroDaUrl) ?? colunas[0] ?? null
  const totalDoDia = (dia.data ?? []).filter((a) => a.status !== 'CANCELADO').length

  const mudarParametro = (nome: string, valor: string | null) =>
    setParametros(
      (atual) => {
        const novos = new URLSearchParams(atual)
        if (valor) novos.set(nome, valor)
        else novos.delete(nome)
        return novos
      },
      { replace: nome === 'barbeiro' },
    )

  return {
    data,
    titulo: formatarDataPorExtenso(data),
    ehHoje,
    nomeDaUnidade: unidade?.nome ?? '',
    unidadeId,
    semUnidade: unidades.isSuccess && lista.length === 0,
    escolhaAUnidade: unidades.isSuccess && lista.length > 1 && unidadeId == null,
    carregando: unidades.isPending || (unidadeId != null && (grade.isPending || dia.isPending)),
    erro: grade.isError || dia.isError,
    vazio: (dia.data ?? []).length === 0,
    resumo: textos.resumoDoDia(ehHoje, totalDoDia),
    colunas,
    inicio: limites.inicio,
    fim: limites.fim,
    agora: horaAgora,
    diaAnterior: () => mudarParametro('data', somarDias(data, -1)),
    proximoDia: () => mudarParametro('data', somarDias(data, 1)),
    irParaHoje: () => mudarParametro('data', null),
    // Celular: um barbeiro por vez.
    barbeiros: colunas.map((c) => ({ id: c.barbeiroId, nome: c.nome })),
    barbeiroSelecionado: selecionada?.barbeiroId ?? '',
    escolherBarbeiro: (id: string) => mudarParametro('barbeiro', id),
    itensDaLista: selecionada
      ? itensDaLista(
          selecionada,
          horaAgora,
          minimoParaAgendar(data, hoje, minutosDoDiaEmSaoPaulo(agora)),
        )
      : [],
    resumoDoBarbeiro: selecionada
      ? textos.agendamentosDe(
          selecionada.agendamentos.filter((a) => a.status !== 'CANCELADO').length,
          selecionada.nome,
        )
      : '',
    abrir: (id: string) => navegar({ pathname: `/agenda/${id}`, search: parametros.toString() }),
    novo,
    abrirNovo: (pedido: PedidoDeNovo = { encaixe: false }) => setNovo(pedido),
    agendarNoLivre: (hora: string) =>
      setNovo({ encaixe: false, barbeiroId: selecionada?.barbeiroId, hora }),
    fecharNovo: () => setNovo(null),
  }
}

export type AgendaDoDiaVM = ReturnType<typeof useAgendaDoDiaVM>
