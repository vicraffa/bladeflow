// Registrar pagamento (SPEC 4.5, P39, painel-v1.md): valor a cobrar fechado no valor devido, forma
// única, gorjeta opcional na mesma forma e desconto pelo link "Aplicar desconto". O valor vem da
// API; as somas aqui são só para exibir.
import { useState } from 'react'
import { toast } from 'sonner'
import {
  deCentavos,
  emCentavos,
  formatarDinheiro,
  formatarHora,
  paraTextoDeValor,
  paraValorDaApi,
} from '@bladeflow/dominio'
import { useAgendamento, type Agendamento } from '@/features/agenda/model/agenda'
import { useMe } from '@/features/sessao/model/sessao'
import { textoDoErro } from '@/lib/erros'
import { useAplicarDesconto, useRegistrarPagamento, type Forma } from '../model/pagamento'
import { textos } from '../textos'

const t = textos.registrar
const td = textos.desconto
/** Igual ao da API (PagamentosDoAtendimento.MOTIVO_DESCONTO_MAXIMO). */
export const MOTIVO_DESCONTO_MAXIMO = 120

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textos.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

/** Soma dos itens avulsos: o máximo do desconto (SPEC 4.5). */
export function somaDosAvulsos(a: Agendamento): string {
  return deCentavos(
    (a.itens ?? [])
      .filter((i) => !i.coberto)
      .reduce((s, i) => s + emCentavos(i.preco ?? '0.00'), 0),
  )
}

/**
 * Confere o desconto digitado antes de enviar. Desconto total (que zera o valor devido) só pelo
 * ADMIN (P39); a API confere de novo.
 */
export function validarDesconto(
  digitado: string,
  maximo: string,
  ehAdmin: boolean,
): { valor: string | null; erro?: string } {
  const valor = paraValorDaApi(digitado)
  if (valor == null) return { valor: null, erro: td.invalido }
  if (emCentavos(valor) > emCentavos(maximo))
    return { valor: null, erro: td.acimaDoMaximo(formatarDinheiro(maximo)) }
  if (!ehAdmin && emCentavos(maximo) > 0 && emCentavos(valor) === emCentavos(maximo))
    return { valor: null, erro: td.totalSoAdmin }
  return { valor }
}

export function useRegistrarPagamentoVM(agendamentoId: number | null, aoFechar: () => void) {
  const consulta = useAgendamento(agendamentoId)
  const me = useMe()
  const registrar = useRegistrarPagamento()
  const aplicar = useAplicarDesconto()
  const [forma, setForma] = useState<Forma>('DINHEIRO')
  const [gorjeta, setGorjeta] = useState('')
  // Uma chave por abertura do diálogo: repetir o envio não registra duas vezes (ADR-0012).
  // Mesma chave para o mesmo pedido (repetição segura); pedido diferente, chave nova (ADR-0012).
  const [chave, setChave] = useState(() => ({ uuid: crypto.randomUUID(), pedido: '' }))
  const [descontoAberto, setDescontoAberto] = useState(false)
  const [desconto, setDesconto] = useState('')
  const [motivoDesconto, setMotivoDesconto] = useState('')

  const a = consulta.data
  const ehAdmin = (me.data?.perfis ?? []).includes('ADMIN')
  const nomeDaForma = textos.formas[forma]
  const gorjetaDaApi = gorjeta.trim() === '' ? '0.00' : paraValorDaApi(gorjeta)
  const devido = a?.valorDevido ?? '0.00'
  const maximo = a ? somaDosAvulsos(a) : '0.00'
  const descontoValidado = descontoAberto ? validarDesconto(desconto, maximo, ehAdmin) : null
  const total =
    gorjetaDaApi == null ? devido : deCentavos(emCentavos(devido) + emCentavos(gorjetaDaApi))
  const temGorjeta = gorjetaDaApi != null && emCentavos(gorjetaDaApi) > 0
  const nadaACobrar = a != null && emCentavos(devido) === 0

  const itens = (a?.itens ?? []).map((i) => ({
    rotulo: `${i.nome} · ${i.duracaoMinutos} min`,
    detalhe: i.coberto ? t.coberto : t.avulso,
    valor: formatarDinheiro(i.coberto ? '0.00' : (i.preco ?? '0.00')),
  }))

  return {
    aberto: agendamentoId != null,
    carregando: consulta.isPending,
    // Sem o agendamento não há valor a mostrar: avisa a falha, com "tentar de novo".
    erro: consulta.isError,
    tentarDeNovo: () => void consulta.refetch(),
    fechar: aoFechar,
    subtitulo: a
      ? `${a.clienteNome} · ${formatarHora(a.inicio ?? '')}–${formatarHora(a.fim ?? '')} · ${a.barbeiroNome ?? ''}`
      : '',
    itens,
    desconto: a?.desconto && emCentavos(a.desconto) > 0 ? `− ${formatarDinheiro(a.desconto)}` : '',
    valorACobrar: formatarDinheiro(devido),
    nadaACobrar,
    forma,
    escolherForma: setForma,
    gorjeta,
    setGorjeta,
    ajudaDaGorjeta: t.gorjetaAjuda(nomeDaForma),
    erroDaGorjeta: gorjetaDaApi == null ? t.gorjetaInvalida : undefined,
    totalRecebido: formatarDinheiro(total),
    detalheDoTotal: t.detalheDoTotal(
      formatarDinheiro(devido),
      temGorjeta && gorjetaDaApi ? formatarDinheiro(gorjetaDaApi) : null,
    ),
    podeRegistrar: a != null && !nadaACobrar && gorjetaDaApi != null && !registrar.isPending,
    registrando: registrar.isPending,
    registrar: async () => {
      if (!a?.id || gorjetaDaApi == null) return
      try {
        const pedido = JSON.stringify({ forma, gorjeta: gorjetaDaApi })
        const uuid = chave.pedido && chave.pedido !== pedido ? crypto.randomUUID() : chave.uuid
        setChave({ uuid, pedido })
        await registrar.mutateAsync({ id: a.id, chave: uuid, forma, gorjeta: gorjetaDaApi })
        toast.success(t.registrado)
        aoFechar()
      } catch (erro) {
        avisar(erro)
      }
    },

    // Desconto antes do pagamento (com pagamento, o desconto muda pela correção).
    descontoAberto,
    abrirDesconto: () => {
      setDesconto(a?.desconto ? paraTextoDeValor(a.desconto) : '')
      setMotivoDesconto('')
      setDescontoAberto(true)
    },
    fecharDesconto: () => setDescontoAberto(false),
    valorDoDesconto: desconto,
    setValorDoDesconto: setDesconto,
    ajudaDoDesconto: td.valorAjuda(formatarDinheiro(maximo)),
    erroDoDesconto: desconto.trim() === '' ? undefined : descontoValidado?.erro,
    motivoDoDesconto: motivoDesconto,
    setMotivoDoDesconto: setMotivoDesconto,
    aplicandoDesconto: aplicar.isPending,
    podeAplicarDesconto:
      descontoValidado?.valor != null &&
      motivoDesconto.trim().length <= MOTIVO_DESCONTO_MAXIMO &&
      !aplicar.isPending,
    erroDoMotivoDoDesconto:
      motivoDesconto.trim().length > MOTIVO_DESCONTO_MAXIMO
        ? td.motivoLongo(MOTIVO_DESCONTO_MAXIMO)
        : undefined,
    aplicarDesconto: async () => {
      if (!a?.id || descontoValidado?.valor == null) return
      try {
        await aplicar.mutateAsync({
          id: a.id,
          desconto: descontoValidado.valor,
          motivoDesconto: motivoDesconto.trim() || undefined,
        })
        toast.success(td.aplicado)
        setDescontoAberto(false)
      } catch (erro) {
        avisar(erro)
      }
    },
  }
}

export type RegistrarPagamentoVM = ReturnType<typeof useRegistrarPagamentoVM>
