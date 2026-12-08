// Minha agenda (`/minha-agenda?data=&agendamento=`), só leitura: o dia do barbeiro em lista, com
// livres, bloqueios, fora da jornada e a hora atual; o detalhe abre pela URL.
import { useEffect, useMemo, useState } from 'react'
import { useSearchParams } from 'react-router'
import {
  dataCivilEmSaoPaulo,
  formatarDataHora,
  formatarDataPorExtenso,
  formatarDinheiro,
  formatarHora,
  hojeEmSaoPaulo,
  minutosDoDiaEmSaoPaulo,
} from '@bladeflow/dominio'
import { paraHora } from '@/features/agenda/grade'
import { useAgendamento, type Agendamento } from '@/features/agenda/model/agenda'
import {
  etiquetasDe,
  itensDaLista,
  limitesDaGrade,
  montarColunas,
  paraCartao,
  somarDias,
  statusNaAgenda,
} from '@/features/agenda/model/montagem'
import { textos as textosDaAgenda } from '@/features/agenda/textos'
import { textos as textosDoPagamento } from '@/features/pagamento/textos'
import { ErroDaApi } from '@/lib/erros'
import { useMeuDia, useMinhaGrade } from '../model/minhaAgenda'
import { textos } from '../textos'

const DATA = /^\d{4}-\d{2}-\d{2}$/
const FIM_DO_DIA = '24:00'

function useAgora(): Date {
  const [agora, setAgora] = useState(() => new Date())
  useEffect(() => {
    const id = setInterval(() => setAgora(new Date()), 60_000)
    return () => clearInterval(id)
  }, [])
  return agora
}

export function useMinhaAgendaVM() {
  const [parametros, setParametros] = useSearchParams()
  const agora = useAgora()
  const hoje = hojeEmSaoPaulo(agora)
  const daUrl = parametros.get('data')
  const data = daUrl && DATA.test(daUrl) ? daUrl : hoje
  const ehHoje = data === hoje
  const horaAgora = ehHoje ? paraHora(minutosDoDiaEmSaoPaulo(agora)) : null

  const grade = useMinhaGrade(data)
  const dia = useMeuDia(data)

  const coluna = useMemo(() => {
    const agendamentos = dia.data ?? []
    const limites = limitesDaGrade(
      grade.data,
      agendamentos.map((a) => paraCartao(a, data)),
    )
    const colunas = montarColunas(grade.data, agendamentos, data, limites, {
      semBarbeiro: textosDaAgenda.status.SEM_BARBEIRO,
      foraDaUnidade: textosDaAgenda.foraDaUnidade,
      semExpediente: textosDaAgenda.semExpediente,
    })
    const [propria, ...outras] = colunas
    if (!propria) return null
    // Atendimento de outra unidade (antes de uma realocação) entra na mesma lista.
    return {
      ...propria,
      agendamentos: [...propria.agendamentos, ...outras.flatMap((c) => c.agendamentos)],
    }
  }, [grade.data, dia.data, data])

  // Livre só daqui para a frente: em dia passado, nenhum.
  const minimo = data < hoje ? FIM_DO_DIA : ehHoje ? horaAgora : null
  const itens = coluna ? itensDaLista(coluna, horaAgora, minimo) : []
  const total = (dia.data ?? []).filter((a) => a.status !== 'CANCELADO').length

  const mudar = (nome: string, valor: string | null) =>
    setParametros((atual) => {
      const novos = new URLSearchParams(atual)
      if (valor) novos.set(nome, valor)
      else novos.delete(nome)
      return novos
    })

  const aberto = Number(parametros.get('agendamento'))
  return {
    data,
    titulo: formatarDataPorExtenso(data),
    ehHoje,
    resumo: textos.resumo(ehHoje, total),
    carregando: grade.isPending || dia.isPending,
    erro: grade.isError || dia.isError,
    tentarDeNovo: () => {
      void grade.refetch()
      void dia.refetch()
    },
    semExpediente: itens.every((i) => i.tipo === 'agora'),
    itens,
    diaAnterior: () => mudar('data', somarDias(data, -1)),
    proximoDia: () => mudar('data', somarDias(data, 1)),
    irParaHoje: () => mudar('data', null),
    agendamentoAberto: Number.isInteger(aberto) && aberto > 0 ? aberto : null,
    abrir: (id: string) => mudar('agendamento', id),
    fechar: () => mudar('agendamento', null),
  }
}

export type MinhaAgendaVM = ReturnType<typeof useMinhaAgendaVM>

const t = textosDaAgenda.detalheVM

/** Detalhe só leitura: o mesmo painel da recepção, sem ações e sem telefone. */
export function detalheSoLeitura(a: Agendamento, agora: Date) {
  const iniciado = new Date(a.inicio ?? 0).getTime() <= agora.getTime()
  const horario = `${formatarHora(a.inicio ?? '')}–${formatarHora(a.fim ?? '')}`
  const ajuda =
    a.status === 'NAO_ATUALIZADO'
      ? textos.naoAtualizado
      : a.status === 'CANCELADO'
        ? t.cancelado(a.canceladoEm ? formatarDataHora(a.canceladoEm) : '')
        : a.status === 'AGENDADO'
          ? iniciado
            ? textos.comecou(formatarHora(a.inicio ?? ''))
            : textos.comeca(formatarHora(a.inicio ?? ''))
          : t.finalizado
  const itens = (a.itens ?? []).map((i) => ({
    rotulo: `${i.nome} · ${i.duracaoMinutos} min`,
    detalhe: i.coberto ? t.coberto : t.avulso,
    coberto: i.coberto === true,
    valor: formatarDinheiro(i.coberto ? '0.00' : (i.preco ?? '0.00')),
  }))
  if (a.desconto && Number(a.desconto) > 0) {
    itens.push({
      rotulo: t.desconto,
      detalhe: '',
      coberto: false,
      valor: `− ${formatarDinheiro(a.desconto)}`,
    })
  }
  const pg = a.pagamento
  const forma = (pg?.forma ?? 'DINHEIRO') as keyof typeof textosDoPagamento.formas
  return {
    cliente: a.clienteNome ?? '',
    status: statusNaAgenda(a),
    subtitulo: t.subtitulo(
      formatarDataPorExtenso(dataCivilEmSaoPaulo(a.inicio ?? '')),
      horario,
      a.barbeiroNome ?? t.semBarbeiro,
      a.unidadeNome ?? '',
    ),
    ajudaDoAtendimento: `${ajuda} ${textos.soLeitura}`,
    iniciado,
    dadosDoCliente: {
      detalhe: '',
      etiqueta: etiquetasDe(a).includes('ASSINATURA') ? ('ASSINATURA' as const) : undefined,
    },
    itens,
    valorDevido: formatarDinheiro(a.valorDevido ?? '0.00'),
    pagamento: pg
      ? {
          titulo: t.pago(textosDoPagamento.formas[forma], formatarDinheiro(pg.valor ?? '0.00')),
          detalhe: t.pagoDetalhe(
            formatarDataHora(pg.registradoEm ?? ''),
            pg.gorjeta && Number(pg.gorjeta) > 0 ? formatarDinheiro(pg.gorjeta) : null,
          ),
        }
      : a.quitado
        ? { titulo: t.nadaACobrar, detalhe: t.nadaACobrarDetalhe }
        : null,
    historico: [],
    ajudaSemPagamento: textos.semPagamento,
  }
}

export function useMeuDetalheVM(id: number) {
  const consulta = useAgendamento(id)
  const a = consulta.data
  return {
    carregando: consulta.isPending,
    naoEncontrado: consulta.error instanceof ErroDaApi && consulta.error.status === 404,
    erro: consulta.isError,
    detalhe: a ? detalheSoLeitura(a, new Date()) : null,
  }
}
