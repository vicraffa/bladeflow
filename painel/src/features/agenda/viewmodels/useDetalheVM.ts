import { useState } from 'react'
import { toast } from 'sonner'
import {
  formatarDataHora,
  formatarDataPorExtenso,
  formatarDinheiro,
  formatarHora,
  formatarTelefone,
  dataCivilEmSaoPaulo,
} from '@bladeflow/dominio'
import { useUnidades } from '@/features/cadastros/model/cadastros'
import { textos as textosDoPagamento, type FormaDePagamento } from '@/features/pagamento/textos'
import { useMe } from '@/features/sessao/model/sessao'
import { ErroDaApi, textoDoErro } from '@/lib/erros'
import {
  useAgendamento,
  useCancelarAgendamento,
  useMudarStatus,
  type Agendamento,
  type MudancaDeStatus,
} from '../model/agenda'
import { etiquetasDe, statusNaAgenda } from '../model/montagem'
import { textos } from '../textos'

const t = textos.detalheVM
type Motivo = 'cliente' | 'barbearia'
export type Correcao = keyof typeof t.opcoes

const HORA = 3_600_000

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textos.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

/**
 * O crédito volta? (SPEC 4.3) Barbearia: sempre. Cliente: só dentro da antecedência da unidade.
 * Sem item coberto, não há crédito envolvido.
 */
export function avisoDoCredito(
  a: Agendamento,
  motivo: Motivo,
  antecedenciaHoras: number,
  agora: Date,
): { texto: string; foraDoPrazo: boolean } {
  if (!(a.itens ?? []).some((i) => i.coberto)) return { texto: t.semCredito, foraDoPrazo: false }
  if (motivo === 'barbearia') return { texto: t.creditoBarbearia, foraDoPrazo: false }
  const noPrazo = new Date(a.inicio ?? 0).getTime() - agora.getTime() >= antecedenciaHoras * HORA
  return noPrazo
    ? { texto: t.creditoNoPrazo(antecedenciaHoras), foraDoPrazo: false }
    : { texto: t.creditoForaDoPrazo(antecedenciaHoras), foraDoPrazo: true }
}

export function useDetalheVM(id: number, aoFechar: () => void) {
  const consulta = useAgendamento(id)
  const unidades = useUnidades()
  const me = useMe()
  const mudar = useMudarStatus()
  const cancelar = useCancelarAgendamento()
  const [cancelamentoAberto, setCancelamentoAberto] = useState(false)
  const [motivo, setMotivo] = useState<Motivo>('cliente')
  const [devolver, setDevolver] = useState(false)
  const [correcaoAberta, setCorrecaoAberta] = useState(false)
  const [correcao, setCorrecao] = useState<Correcao | ''>('')
  const [devolverNaCorrecao, setDevolverNaCorrecao] = useState(false)

  const a = consulta.data
  const agora = new Date()
  const ehAdmin = (me.data?.perfis ?? []).includes('ADMIN')
  const unidade = unidades.data?.find((u) => u.id === a?.unidadeId)
  const antecedencia = unidade?.antecedenciaCancelamentoHoras ?? 24

  async function mudarStatus(mudanca: MudancaDeStatus, sucesso: string) {
    try {
      await mudar.mutateAsync({ id, mudanca })
      toast.success(sucesso)
      return true
    } catch (erro) {
      avisar(erro)
      return false
    }
  }

  if (!a) {
    return {
      pronto: false as const,
      carregando: consulta.isPending,
      // Só 404 é "não encontrado"; outra falha (rede, 500) mostra o erro com "tentar de novo".
      naoEncontrado: consulta.error instanceof ErroDaApi && consulta.error.status === 404,
      erro:
        consulta.isError && !(consulta.error instanceof ErroDaApi && consulta.error.status === 404),
      tentarDeNovo: () => void consulta.refetch(),
      aberto: true,
      fechar: aoFechar,
    }
  }

  const status = statusNaAgenda(a)
  const iniciado = new Date(a.inicio ?? 0).getTime() <= agora.getTime()
  const horario = `${formatarHora(a.inicio ?? '')}–${formatarHora(a.fim ?? '')}`
  const ativo = a.status === 'AGENDADO'
  const aviso = avisoDoCredito(a, motivo, antecedencia, agora)
  const devolveNaCorrecao =
    ehAdmin && correcao === 'CLIENTE' && (a.itens ?? []).some((i) => i.coberto)
  const quemFez = (m: Motivo): 'CLIENTE' | 'BARBEARIA' =>
    m === 'cliente' ? 'CLIENTE' : 'BARBEARIA'

  const ajuda =
    a.status === 'NAO_ATUALIZADO'
      ? t.naoAtualizado
      : a.status === 'CANCELADO'
        ? t.cancelado(a.canceladoEm ? formatarDataHora(a.canceladoEm) : '')
        : ativo
          ? iniciado
            ? t.comecou(formatarHora(a.inicio ?? ''))
            : t.vaiComecar(formatarHora(a.inicio ?? ''))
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
  const pagamento = pg
    ? {
        titulo: t.pago(
          textosDoPagamento.formas[(pg.forma ?? 'DINHEIRO') as FormaDePagamento],
          formatarDinheiro(pg.valor ?? '0.00'),
        ),
        detalhe: t.pagoDetalhe(
          formatarDataHora(pg.registradoEm ?? ''),
          pg.gorjeta && Number(pg.gorjeta) > 0 ? formatarDinheiro(pg.gorjeta) : null,
        ),
      }
    : a.quitado
      ? { titulo: t.nadaACobrar, detalhe: t.nadaACobrarDetalhe }
      : null

  return {
    pronto: true as const,
    carregando: false,
    naoEncontrado: false,
    erro: false,
    aberto: true,
    fechar: aoFechar,
    cliente: a.clienteNome ?? '',
    status,
    subtitulo: t.subtitulo(
      formatarDataPorExtenso(dataCivilEmSaoPaulo(a.inicio ?? '')),
      horario,
      a.barbeiroNome ?? t.semBarbeiro,
      a.unidadeNome ?? '',
    ),
    ajudaDoAtendimento: ajuda,
    iniciado,
    dadosDoCliente: {
      detalhe: a.clienteTelefone ? formatarTelefone(a.clienteTelefone) : '',
      etiqueta: etiquetasDe(a).includes('ASSINATURA') ? ('ASSINATURA' as const) : undefined,
    },
    itens,
    valorDevido: formatarDinheiro(a.valorDevido ?? '0.00'),
    pagamento,
    mudando: mudar.isPending || cancelar.isPending,
    concluir:
      ativo && a.barbeiroId != null
        ? () => void mudarStatus({ status: 'CONCLUIDO' }, t.concluido)
        : undefined,
    naoCompareceu:
      ativo && a.barbeiroId != null
        ? () => void mudarStatus({ status: 'NAO_COMPARECEU' }, t.naoCompareceu)
        : undefined,
    corrigir: a.status === 'NAO_ATUALIZADO' ? () => setCorrecaoAberta(true) : undefined,
    abrirCancelamento: ativo ? () => setCancelamentoAberto(true) : undefined,

    // Cancelamento
    cancelamento: {
      aberto: cancelamentoAberto,
      fechar: () => setCancelamentoAberto(false),
      subtitulo: `${a.clienteNome} · ${horario} · ${a.barbeiroNome ?? t.semBarbeiro}`,
      motivo,
      escolherMotivo: (m: Motivo) => {
        setMotivo(m)
        setDevolver(false)
      },
      avisoDeCredito: aviso.texto,
      foraDoPrazo: aviso.foraDoPrazo,
      podeDevolverMesmoAssim: ehAdmin && aviso.foraDoPrazo,
      devolverMesmoAssim: devolver,
      setDevolverMesmoAssim: setDevolver,
      cancelando: cancelar.isPending,
      confirmar: async () => {
        try {
          await cancelar.mutateAsync({
            id,
            motivo: quemFez(motivo),
            devolverMesmoAssim: ehAdmin && aviso.foraDoPrazo && devolver,
          })
          toast.success(t.cancelamento)
          setCancelamentoAberto(false)
        } catch (erro) {
          avisar(erro)
        }
      },
    },

    // Correção do NAO_ATUALIZADO. Já passou do horário: cancelar pelo cliente fica sempre fora do
    // prazo, e só o ADMIN pode devolver o crédito mesmo assim (P35), se houver crédito.
    correcao: {
      aberto: correcaoAberta,
      fechar: () => setCorrecaoAberta(false),
      subtitulo: `${a.clienteNome} · ${horario} · ${a.barbeiroNome ?? t.semBarbeiro}`,
      opcoes: (Object.keys(t.opcoes) as Correcao[]).map((k) => ({ id: k, ...t.opcoes[k] })),
      selecionada: correcao,
      escolher: (k: string) => {
        setCorrecao(k as Correcao)
        setDevolverNaCorrecao(false)
      },
      podeDevolverMesmoAssim: devolveNaCorrecao,
      devolverMesmoAssim: devolverNaCorrecao,
      setDevolverMesmoAssim: setDevolverNaCorrecao,
      salvando: mudar.isPending,
      salvar: async () => {
        if (!correcao) return
        const mudanca: MudancaDeStatus =
          correcao === 'CLIENTE' || correcao === 'BARBEARIA'
            ? {
                status: 'CANCELADO',
                motivo: correcao,
                ...(devolveNaCorrecao && devolverNaCorrecao ? { devolverMesmoAssim: true } : {}),
              }
            : { status: correcao }
        if (await mudarStatus(mudanca, t.corrigido)) setCorrecaoAberta(false)
      },
    },
  }
}

export type DetalheVM = ReturnType<typeof useDetalheVM>
