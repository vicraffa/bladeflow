import { ErroDaApi, textoDoErro } from '@bladeflow/api-client'
import { formatarDinheiro } from '@bladeflow/dominio'
import { useLocalSearchParams, useRouter } from 'expo-router'
import { useState } from 'react'
import { useAgora } from '@/lib/useAgora'
import type { Agendamento } from '../model/agendamento'
import { useCancelarMeu, useMeuAgendamento, useUnidades } from '../model/agendamento'
import { errosDoCancelamento, textos } from '../textos'
import { itensComValor, quandoCurto, quandoPorExtenso } from './formatos'

const t = textos.detalhe

/**
 * O valor no rodapé dos serviços: o que falta pagar enquanto o horário está de pé, o valor do
 * atendimento depois de concluído e nada quando foi cancelado ou faltou.
 */
function valorDoAtendimento(a: Agendamento | undefined) {
  if (!a?.valorDevido || Number(a.valorDevido) <= 0) return null
  const valor = formatarDinheiro(a.valorDevido)
  if (a.status === 'AGENDADO' || a.status === 'NAO_ATUALIZADO') {
    return { rotulo: textos.agendar.resumo.total, valor }
  }
  if (a.status === 'CONCLUIDO') return { rotulo: t.valorDoAtendimento, valor }
  return null
}
const HORA_MS = 60 * 60 * 1000

function mensagem(erro: unknown): string {
  const texto = textoDoErro(erro, errosDoCancelamento)
  return texto.mensagem ? `${texto.titulo} ${texto.mensagem}` : texto.titulo
}

/**
 * Detalhe de um agendamento meu e o cancelamento pelo app (SPEC 4.3, P35): até o início do
 * horário, dentro ou fora do prazo da unidade. O aviso do prazo é só informativo; quem decide se
 * o crédito volta é a API, e a tela de cancelado mostra a decisão dela.
 */
export function useDetalheVM() {
  const roteador = useRouter()
  const { id: idDaRota } = useLocalSearchParams<{ id: string }>()
  const id = Number(idDaRota)
  const consulta = useMeuAgendamento(id)
  const unidades = useUnidades()
  const cancelar = useCancelarMeu()
  const [confirmando, setConfirmando] = useState(false)
  const [erro, setErro] = useState<string | null>(null)
  const [comecou, setComecou] = useState(false)

  const a = consulta.data
  const agora = useAgora()
  const inicio = a?.inicio ? Date.parse(a.inicio) : null
  const temCredito = (a?.itens ?? []).some((i) => i.coberto)
  const podeCancelar = a?.status === 'AGENDADO' && inicio !== null && agora < inicio && !comecou

  // Aviso do prazo da unidade (antecedência em horas), só quando há crédito de assinatura.
  let prazo: string | null = null
  if (podeCancelar && temCredito && inicio !== null) {
    const unidade = unidades.data?.find((u) => u.id === a?.unidadeId)
    const horas = unidade?.antecedenciaCancelamentoHoras
    if (horas === undefined) prazo = t.prazo.semUnidade
    else if (horas === 0) prazo = t.prazo.ateOInicio
    else {
      const limite = new Date(inicio - horas * HORA_MS).toISOString()
      prazo =
        agora <= inicio - horas * HORA_MS
          ? t.prazo.dentro(quandoCurto(limite))
          : t.prazo.fora(quandoCurto(limite))
    }
  }

  let cancelamento: string | null = null
  if (a?.status === 'CANCELADO') {
    const quando = a.canceladoEm ? `em ${quandoCurto(a.canceladoEm)}` : ''
    cancelamento =
      a.motivoCancelamento === 'BARBEARIA'
        ? t.canceladoPelaBarbearia(quando)
        : t.canceladoPorVoce(quando)
  }

  const resultado = cancelar.data
  const naoEncontrado = consulta.error instanceof ErroDaApi && consulta.error.status === 404

  return {
    carregando: consulta.isPending,
    erroAoCarregar: consulta.isError ? (naoEncontrado ? t.naoEncontrado : t.erro) : null,
    podeTentarDeNovo: consulta.isError && !naoEncontrado,
    recarregar: () => void consulta.refetch(),
    voltar: () => (roteador.canGoBack() ? roteador.back() : roteador.replace('/')),
    quando: quandoPorExtenso(a?.inicio),
    unidade: a?.unidadeNome ?? '',
    barbeiro: a?.barbeiroNome ?? textos.inicio.semBarbeiro,
    status: textos.inicio.status[a?.status ?? ''] ?? '',
    cancelamento,
    itens: a ? itensComValor(a) : [],
    valor: valorDoAtendimento(a),
    jaComecou: a?.status === 'AGENDADO' && !podeCancelar,
    podeCancelar,
    prazo,
    confirmando,
    pedirCancelamento: () => {
      setErro(null)
      setConfirmando(true)
    },
    desistir: () => setConfirmando(false),
    cancelando: cancelar.isPending,
    confirmarCancelamento: () => {
      setErro(null)
      cancelar.mutate(id, {
        onSuccess: () => setConfirmando(false),
        onError: (e) => {
          setErro(mensagem(e))
          if (e instanceof ErroDaApi && e.codigo === 'JA_COMECOU') {
            setComecou(true)
            setConfirmando(false)
          }
          // O agendamento é relido pelo model (invalidação no fim do cancelamento).
          if (e instanceof ErroDaApi && e.codigo === 'STATUS_INVALIDO') setConfirmando(false)
        },
      })
    },
    erro,
    /** Depois de cancelar: o que a API decidiu sobre o crédito (só quando havia crédito). */
    cancelado: resultado
      ? {
          credito: temCredito
            ? resultado.devolveCredito
              ? t.cancelado.devolveu
              : t.cancelado.naoDevolveu
            : null,
        }
      : null,
  }
}

export type DetalheVM = ReturnType<typeof useDetalheVM>
