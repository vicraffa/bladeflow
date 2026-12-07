// Ações só do ADMIN sobre a assinatura (SPEC 4.4, P29, P37, P39), usadas na lista de Assinaturas e
// na ficha do cliente: contratar, renovar, cancelar no fim do ciclo, desfazer e corrigir o
// pagamento do ciclo (só forma e gorjeta, com motivo). Contratar e renovar levam o pagamento junto.
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { toast } from 'sonner'
import {
  emCentavos,
  formatarData,
  formatarDinheiro,
  paraTextoDeValor,
  paraValorDaApi,
} from '@bladeflow/dominio'
import { useUnidades } from '@/features/cadastros/model/cadastros'
import { textos as textosDoPagamento } from '@/features/pagamento/textos'
import {
  MOTIVO_MAXIMO,
  MOTIVO_MINIMO,
  type PagamentoDoDetalheVM,
} from '@/features/pagamento/viewmodels/usePagamentoDoDetalheVM'
import { useMe } from '@/features/sessao/model/sessao'
import { textoDoErro } from '@/lib/erros'
import type { Esquemas } from '@bladeflow/api-client'
import {
  useCancelar,
  useContratar,
  useCorrigirPagamentoDoCiclo,
  useDesfazerCancelamento,
  usePlanos,
  useRenovar,
  type Assinatura,
  type Forma,
} from '../model/assinaturas'
import { textos } from '../textos'

type Ciclo = Esquemas['CicloResposta']

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, { ...textosDoPagamento.erros, ...textos.erros })
  toast.error(texto.titulo, { description: texto.mensagem })
}

const nomeDaForma = (f: Forma) => textosDoPagamento.formas[f]

/** O que dá para fazer com a assinatura agora (só ADMIN; a atendente só lê). */
export function acoesPossiveis(a: Assinatura) {
  const emVigor = a.status === 'ATIVA'
  const agendado = a.cancelamentoAgendadoEm != null
  const motivoSemRenovar =
    a.status === 'CANCELADA'
      ? textos.renovarIndisponivel.cancelada
      : agendado
        ? textos.renovarIndisponivel.cancelamento
        : a.cicloFuturo
          ? textos.renovarIndisponivel.cicloFuturo
          : null
  return {
    renovar: motivoSemRenovar == null,
    motivoSemRenovar,
    cancelar: emVigor && !agendado,
    desfazer: emVigor && agendado,
  }
}

/** Chave por pedido: o mesmo pedido repete a chave; pedido diferente ganha outra (ADR-0012). */
function useChave() {
  const [chave, setChave] = useState(() => ({ uuid: crypto.randomUUID(), pedido: '' }))
  return {
    para: (pedido: string) => {
      const uuid = chave.pedido && chave.pedido !== pedido ? crypto.randomUUID() : chave.uuid
      setChave({ uuid, pedido })
      return uuid
    },
    nova: () => setChave({ uuid: crypto.randomUUID(), pedido: '' }),
  }
}

export function useAcoesDaAssinatura() {
  const me = useMe()
  const ehAdmin = (me.data?.perfis ?? []).includes('ADMIN')
  const [parametros] = useSearchParams()
  const unidadeDoTopo = Number(parametros.get('unidade')) || null

  const [contratando, setContratando] = useState<{ clienteId: number; nome: string } | null>(null)
  const [renovando, setRenovando] = useState<{ a: Assinatura; ultimo: Ciclo } | null>(null)
  const [cancelando, setCancelando] = useState<Assinatura | null>(null)
  const [corrigindo, setCorrigindo] = useState<{ ciclo: Ciclo } | null>(null)
  const [planoId, setPlanoId] = useState('')
  const [unidade, setUnidade] = useState('')
  const [forma, setForma] = useState<Forma>('DINHEIRO')
  const chave = useChave()

  const aberto = contratando != null || renovando != null
  const unidades = useUnidades()
  const planos = usePlanos(aberto, renovando != null)
  const contratar = useContratar()
  const renovar = useRenovar()
  const cancelar = useCancelar()
  const desfazer = useDesfazerCancelamento()
  const corrigir = useCorrigirPagamentoDoCiclo()

  const ativas = (unidades.data ?? []).filter((u) => u.ativa !== false)
  const opcoesDeUnidade = ativas.map((u) => ({ id: String(u.id), nome: u.nome ?? '' }))
  const unidadeInicial = () =>
    String(
      ativas.find((u) => u.id === unidadeDoTopo)?.id ?? (ativas.length === 1 ? ativas[0]!.id : ''),
    )
  const preparar = () => {
    setForma('DINHEIRO')
    setUnidade(unidadeInicial())
    chave.nova()
  }

  // Contratar
  const listaDePlanos = (planos.data ?? []).filter((p) => p.ativo !== false)
  const plano = listaDePlanos.find((p) => String(p.id) === planoId)
  // Renovar: o preço atual do plano da assinatura, mesmo inativo (P37)
  const planoDaRenovacao = renovando
    ? (planos.data ?? []).find((p) => p.id === renovando.a.planoId)
    : undefined
  const vencida = renovando
    ? renovando.a.status === 'EXPIRADA' ||
      (renovando.a.cicloAtual == null && renovando.a.cicloFuturo == null)
    : false

  // Corrigir o pagamento do ciclo
  const pago = corrigindo?.ciclo.pagamento
  const [formaCorrigida, setFormaCorrigida] = useState<Forma>('DINHEIRO')
  const [gorjeta, setGorjeta] = useState('')
  const [motivo, setMotivo] = useState('')
  const gorjetaAtual = pago?.gorjeta ?? '0.00'
  const gorjetaNova = gorjeta.trim() === '' ? '0.00' : paraValorDaApi(gorjeta)
  const mudancas: Esquemas['CorrecaoRequest'] = { motivo: motivo.trim() }
  if (pago && formaCorrigida !== pago.forma) mudancas.forma = formaCorrigida
  if (gorjetaNova != null && emCentavos(gorjetaNova) !== emCentavos(gorjetaAtual))
    mudancas.gorjeta = gorjetaNova
  const motivoOk = motivo.trim().length >= MOTIVO_MINIMO && motivo.trim().length <= MOTIVO_MAXIMO
  const resumo = (f: Forma | undefined, gj: string) =>
    textosDoPagamento.corrigir.resumo(
      nomeDaForma(f ?? 'DINHEIRO'),
      formatarDinheiro(pago?.valor ?? '0.00'),
      formatarDinheiro(gj),
    )

  return {
    ehAdmin,

    abrirContratacao: (clienteId: number, nome: string) => {
      preparar()
      setPlanoId('')
      setContratando({ clienteId, nome })
    },
    contratacao: {
      aberto: contratando != null,
      fechar: () => setContratando(null),
      subtitulo: contratando?.nome ?? '',
      carregando: planos.isPending || unidades.isPending,
      erro: planos.isError || unidades.isError,
      tentarDeNovo: () => void Promise.all([planos.refetch(), unidades.refetch()]),
      planos: listaDePlanos.map((p) => ({
        id: String(p.id),
        nome: p.nome ?? '',
        preco: formatarDinheiro(p.preco ?? '0.00'),
        detalhe: textos.contratar.detalhePlano(p.duracaoMeses ?? 1, p.maxAgendamentosFuturos ?? 0),
      })),
      planoId,
      escolherPlano: setPlanoId,
      unidades: opcoesDeUnidade,
      unidade,
      escolherUnidade: setUnidade,
      forma,
      escolherForma: setForma,
      rotuloDoBotao: plano
        ? textos.contratar.confirmar(formatarDinheiro(plano.preco ?? '0.00'), nomeDaForma(forma))
        : textos.contratar.titulo,
      podeConfirmar: plano != null && unidade !== '' && !contratar.isPending,
      salvando: contratar.isPending,
      confirmar: async () => {
        if (!contratando || !plano || !unidade) return
        const pedido = {
          clienteId: contratando.clienteId,
          planoId: plano.id ?? 0,
          unidadeId: Number(unidade),
          forma,
        }
        try {
          await contratar.mutateAsync({ ...pedido, chave: chave.para(JSON.stringify(pedido)) })
          toast.success(textos.contratar.contratada)
          setContratando(null)
        } catch (erro) {
          avisar(erro)
        }
      },
    },

    abrirRenovacao: (a: Assinatura, ultimo: Ciclo) => {
      preparar()
      setRenovando({ a, ultimo })
    },
    renovacao: {
      aberto: renovando != null,
      fechar: () => setRenovando(null),
      subtitulo: renovando
        ? `${renovando.a.clienteNome} · ${textos.renovar.resumo(renovando.a.planoNome ?? '', (renovando.ultimo.numero ?? 0) + 1)}`
        : '',
      inicio: renovando
        ? vencida
          ? textos.renovar.vencida
          : textos.renovar.antecipada(formatarData(renovando.ultimo.fim ?? ''))
        : '',
      carregando: planos.isPending || unidades.isPending,
      erro: planos.isError || unidades.isError,
      tentarDeNovo: () => void Promise.all([planos.refetch(), unidades.refetch()]),
      preco: planoDaRenovacao ? formatarDinheiro(planoDaRenovacao.preco ?? '0.00') : '',
      unidades: opcoesDeUnidade,
      unidade,
      escolherUnidade: setUnidade,
      forma,
      escolherForma: setForma,
      rotuloDoBotao: planoDaRenovacao
        ? textos.renovar.confirmar(
            formatarDinheiro(planoDaRenovacao.preco ?? '0.00'),
            nomeDaForma(forma),
          )
        : textos.renovar.titulo,
      podeConfirmar: planoDaRenovacao != null && unidade !== '' && !renovar.isPending,
      salvando: renovar.isPending,
      confirmar: async () => {
        if (!renovando || !unidade) return
        const pedido = {
          id: renovando.a.id ?? 0,
          numeroCiclo: (renovando.ultimo.numero ?? 0) + 1,
          unidadeId: Number(unidade),
          forma,
        }
        try {
          await renovar.mutateAsync({ ...pedido, chave: chave.para(JSON.stringify(pedido)) })
          toast.success(textos.renovar.renovada)
          setRenovando(null)
        } catch (erro) {
          avisar(erro)
        }
      },
    },

    abrirCancelamento: (a: Assinatura) => setCancelando(a),
    cancelamento: {
      aberto: cancelando != null,
      fechar: () => setCancelando(null),
      subtitulo: cancelando ? `${cancelando.clienteNome} · ${cancelando.planoNome}` : '',
      efeito: cancelando ? textos.cancelar.efeito(formatarData(cancelando.validoAte ?? '')) : '',
      salvando: cancelar.isPending,
      confirmar: async () => {
        if (!cancelando?.id) return
        try {
          await cancelar.mutateAsync(cancelando.id)
          toast.success(textos.cancelar.agendado)
          setCancelando(null)
        } catch (erro) {
          avisar(erro)
        }
      },
    },

    desfazendo: desfazer.isPending,
    desfazer: async (id: number) => {
      try {
        await desfazer.mutateAsync(id)
        toast.success(textos.cancelar.desfeito)
      } catch (erro) {
        avisar(erro)
      }
    },

    abrirCorrecao: (ciclo: Ciclo) => {
      setFormaCorrigida((ciclo.pagamento?.forma ?? 'DINHEIRO') as Forma)
      setGorjeta(paraTextoDeValor(ciclo.pagamento?.gorjeta ?? '0.00'))
      setMotivo('')
      setCorrigindo({ ciclo })
    },
    subtituloDaCorrecao: corrigindo ? textos.corrigirCiclo(corrigindo.ciclo.numero ?? 0) : '',
    correcao: {
      aberto: corrigindo != null,
      fechar: () => setCorrigindo(null),
      soFormaEGorjeta: true,
      forma: formaCorrigida,
      escolherForma: setFormaCorrigida,
      gorjeta,
      setGorjeta,
      erroDaGorjeta: gorjetaNova == null ? textosDoPagamento.registrar.gorjetaInvalida : undefined,
      desconto: '',
      setDesconto: () => undefined,
      erroDoDesconto: undefined,
      motivoDesconto: '',
      erroDoMotivoDoDesconto: undefined,
      setMotivoDesconto: () => undefined,
      motivo,
      setMotivo,
      antes: pago ? resumo(pago.forma as Forma, gorjetaAtual) : '',
      depois: pago ? resumo(formaCorrigida, gorjetaNova ?? gorjetaAtual) : '',
      descontoMuda: false,
      podeSalvar:
        (mudancas.forma != null || mudancas.gorjeta != null) &&
        motivoOk &&
        gorjetaNova != null &&
        !corrigir.isPending,
      salvando: corrigir.isPending,
      salvar: async () => {
        if (!pago?.id) return
        try {
          await corrigir.mutateAsync({ id: pago.id, correcao: mudancas })
          toast.success(textosDoPagamento.corrigir.corrigido)
          setCorrigindo(null)
        } catch (erro) {
          avisar(erro)
        }
      },
    } satisfies PagamentoDoDetalheVM['correcao'],
  }
}

export type AcoesDaAssinaturaVM = ReturnType<typeof useAcoesDaAssinatura>
