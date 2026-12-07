// Pagamento registrado no detalhe (painel-v1.md, tela 14): bloco "Pago no <forma>", corrigir (motivo
// obrigatório, P28) e anular (motivo obrigatório; nada é apagado), com o histórico de anulados e
// correções. Pagamento do ciclo da assinatura: só forma e gorjeta, e não se anula (P39).
import { useState } from 'react'
import { toast } from 'sonner'
import {
  emCentavos,
  formatarDataHora,
  formatarDinheiro,
  paraTextoDeValor,
  paraValorDaApi,
} from '@bladeflow/dominio'
import type { Agendamento } from '@/features/agenda/model/agenda'
import { useMe } from '@/features/sessao/model/sessao'
import { textoDoErro } from '@/lib/erros'
import {
  useAnularPagamento,
  useCorrigirPagamento,
  usePagamentos,
  type CorrecaoDoPagamento,
  type Forma,
  type Pagamento,
} from '../model/pagamento'
import { textos } from '../textos'
import { MOTIVO_DESCONTO_MAXIMO, somaDosAvulsos, validarDesconto } from './useRegistrarPagamentoVM'

const tr = textos.registrado
const tc = textos.corrigir
const ta = textos.anular
export const MOTIVO_MINIMO = 3
export const MOTIVO_MAXIMO = 200
const CAMPOS_DA_CORRECAO = [
  ['forma', 'Forma'],
  ['valor', 'Valor'],
  ['gorjeta', 'Gorjeta'],
  ['desconto', 'Desconto'],
  ['motivoDesconto', 'Motivo do desconto'],
] as const

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textos.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

const nomeDaForma = (forma?: string) => textos.formas[(forma ?? 'DINHEIRO') as Forma]
const motivoValido = (motivo: string) =>
  motivo.trim().length >= MOTIVO_MINIMO && motivo.trim().length <= MOTIVO_MAXIMO

type Retrato = Record<string, unknown> | null | undefined

/** "Forma: Pix → Cartão · Gorjeta: R$ 0,00 → R$ 3,00": só o que mudou na correção (tela 14). */
export function oQueMudou(antes: Retrato, depois: Retrato): string {
  const texto = (campo: string, v: unknown) => {
    if (v == null || v === '') return '—'
    if (campo === 'forma') return nomeDaForma(String(v))
    if (campo === 'motivoDesconto') return String(v)
    return formatarDinheiro(String(v))
  }
  return CAMPOS_DA_CORRECAO.filter(([campo]) => antes?.[campo] !== depois?.[campo])
    .map(
      ([campo, rotulo]) =>
        `${rotulo}: ${texto(campo, antes?.[campo])} → ${texto(campo, depois?.[campo])}`,
    )
    .join(' · ')
}

/** Linhas do histórico: anulados (riscados) e correções, do mais recente ao mais antigo. */
export function historicoDoPagamento(pagamentos: Pagamento[]) {
  const linhas: { texto: string; detalhe: string; quando: string; riscado: boolean }[] = []
  for (const p of pagamentos) {
    for (const c of p.correcoes ?? []) {
      linhas.push({
        texto: tr.correcao(c.usuarioNome ?? '', c.motivo ?? ''),
        detalhe: oQueMudou(c.antes as Retrato, c.depois as Retrato),
        quando: c.ocorridoEm ?? '',
        riscado: false,
      })
    }
    if (p.anuladoEm) {
      linhas.push({
        texto: tr.anulado(nomeDaForma(p.forma), formatarDinheiro(p.valor ?? '0.00')),
        detalhe: tr.anuladoPor(p.anuladoPorNome ?? '', p.motivoAnulacao ?? ''),
        quando: p.anuladoEm,
        riscado: true,
      })
    }
  }
  return linhas.sort((x, y) => y.quando.localeCompare(x.quando))
}

export function usePagamentoDoDetalheVM(a: Agendamento | undefined) {
  const pagamentos = usePagamentos(a?.id ?? null)
  const me = useMe()
  const corrigir = useCorrigirPagamento()
  const anular = useAnularPagamento()
  const [correcaoAberta, setCorrecaoAberta] = useState(false)
  const [forma, setForma] = useState<Forma>('DINHEIRO')
  const [gorjeta, setGorjeta] = useState('')
  const [desconto, setDesconto] = useState('')
  const [motivoDesconto, setMotivoDesconto] = useState('')
  const [motivo, setMotivo] = useState('')
  const [anulacaoAberta, setAnulacaoAberta] = useState(false)
  const [motivoAnulacao, setMotivoAnulacao] = useState('')

  const lista = pagamentos.data ?? []
  const valido = lista.find((p) => !p.anuladoEm)
  // O detalhe do agendamento não recebe pagamento do ciclo (a API filtra pelo agendamento); o
  // modo "só forma e gorjeta" fica pronto para a tela de Assinaturas (painel-v1.md).
  const doCiclo = valido?.cicloId != null
  const ehAdmin = (me.data?.perfis ?? []).includes('ADMIN')
  const descontoAtual = a?.desconto ?? '0.00'
  const gorjetaAtual = valido?.gorjeta ?? '0.00'

  const gorjetaNova = gorjeta.trim() === '' ? '0.00' : paraValorDaApi(gorjeta)
  const descontoNovo =
    doCiclo || !a ? { valor: descontoAtual } : validarDesconto(desconto, somaDosAvulsos(a), ehAdmin)
  const mudancas: CorrecaoDoPagamento = { motivo: motivo.trim() }
  if (valido && forma !== valido.forma) mudancas.forma = forma
  if (gorjetaNova != null && emCentavos(gorjetaNova) !== emCentavos(gorjetaAtual))
    mudancas.gorjeta = gorjetaNova
  if (descontoNovo.valor != null && emCentavos(descontoNovo.valor) !== emCentavos(descontoAtual)) {
    mudancas.desconto = descontoNovo.valor
    if (motivoDesconto.trim()) mudancas.motivoDesconto = motivoDesconto.trim()
  }
  const algoMudou = mudancas.forma != null || mudancas.gorjeta != null || mudancas.desconto != null

  const resumo = (f: string | undefined, valor: string, gj: string) =>
    tc.resumo(nomeDaForma(f), formatarDinheiro(valor), formatarDinheiro(gj))

  return {
    carregando: pagamentos.isPending,
    /** Bloco verde do pagamento válido; null sem pagamento válido. */
    valido: valido
      ? {
          titulo: tr.pago(
            nomeDaForma(valido.forma),
            formatarDinheiro(valido.valor ?? '0.00'),
            valido.gorjeta && emCentavos(valido.gorjeta) > 0
              ? formatarDinheiro(valido.gorjeta)
              : null,
          ),
          detalhe: tr.quem(
            valido.registradoPorNome ?? '',
            formatarDataHora(valido.registradoEm ?? ''),
            a?.unidadeNome ?? '',
          ),
        }
      : null,
    historico: historicoDoPagamento(lista),

    abrirCorrecao: valido
      ? () => {
          setForma((valido.forma ?? 'DINHEIRO') as Forma)
          setGorjeta(paraTextoDeValor(gorjetaAtual))
          setDesconto(paraTextoDeValor(descontoAtual))
          setMotivoDesconto('')
          setMotivo('')
          setCorrecaoAberta(true)
        }
      : undefined,
    abrirAnulacao:
      valido && !doCiclo
        ? () => {
            setMotivoAnulacao('')
            setAnulacaoAberta(true)
          }
        : undefined,

    correcao: {
      aberto: correcaoAberta,
      fechar: () => setCorrecaoAberta(false),
      soFormaEGorjeta: doCiclo,
      forma,
      escolherForma: setForma,
      gorjeta,
      setGorjeta,
      erroDaGorjeta: gorjetaNova == null ? textos.registrar.gorjetaInvalida : undefined,
      desconto,
      setDesconto,
      erroDoDesconto: doCiclo ? undefined : descontoNovo.erro,
      motivoDesconto,
      erroDoMotivoDoDesconto:
        motivoDesconto.trim().length > MOTIVO_DESCONTO_MAXIMO
          ? textos.desconto.motivoLongo(MOTIVO_DESCONTO_MAXIMO)
          : undefined,
      setMotivoDesconto,
      motivo,
      setMotivo,
      antes: valido ? resumo(valido.forma, valido.valor ?? '0.00', gorjetaAtual) : '',
      depois: valido
        ? resumo(
            forma,
            // O valor novo é calculado pela API; aqui só a forma e a gorjeta mudam o resumo.
            valido.valor ?? '0.00',
            gorjetaNova ?? gorjetaAtual,
          )
        : '',
      descontoMuda: mudancas.desconto != null,
      podeSalvar:
        algoMudou &&
        motivoValido(motivo) &&
        gorjetaNova != null &&
        descontoNovo.valor != null &&
        motivoDesconto.trim().length <= MOTIVO_DESCONTO_MAXIMO &&
        !corrigir.isPending,
      salvando: corrigir.isPending,
      salvar: async () => {
        if (!valido?.id) return
        try {
          await corrigir.mutateAsync({ id: valido.id, correcao: mudancas })
          toast.success(tc.corrigido)
          setCorrecaoAberta(false)
        } catch (erro) {
          avisar(erro)
        }
      },
    },

    anulacao: {
      aberto: anulacaoAberta,
      fechar: () => setAnulacaoAberta(false),
      resumo: valido ? resumo(valido.forma, valido.valor ?? '0.00', gorjetaAtual) : '',
      motivo: motivoAnulacao,
      setMotivo: setMotivoAnulacao,
      podeAnular: motivoValido(motivoAnulacao) && !anular.isPending,
      anulando: anular.isPending,
      anular: async () => {
        if (!valido?.id) return
        try {
          await anular.mutateAsync({ id: valido.id, motivo: motivoAnulacao.trim() })
          toast.success(ta.anulado)
          setAnulacaoAberta(false)
        } catch (erro) {
          avisar(erro)
        }
      },
    },
  }
}

export type PagamentoDoDetalheVM = ReturnType<typeof usePagamentoDoDetalheVM>
