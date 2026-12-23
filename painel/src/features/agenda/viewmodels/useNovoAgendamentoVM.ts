import { useState } from 'react'
import { toast } from 'sonner'
import {
  formatarDataPorExtenso,
  formatarDinheiro,
  formatarHora,
  formatarTelefone,
  hojeEmSaoPaulo,
  instanteEmSaoPaulo,
} from '@bladeflow/dominio'
import { ErroDaApi, textoDoErro } from '@/lib/erros'
import { useBarbeiros, useServicos } from '@/shared/model/catalogo'
import { emMinutos, paraHora } from '../grade'
import {
  useAgendaDoDia,
  useBuscaDeClientes,
  useCadastrarCliente,
  useCriarAgendamento,
  useDisponibilidade,
  useGradeDoDia,
  BUSCA_MINIMA,
  type ClienteVisto,
} from '../model/agenda'
import type { OpcaoDeBarbeiro, OpcaoDeHorario } from '../views/Paineis'
import { textos } from '../textos'

const t = textos.formNovo
export const QUALQUER_UM = 'qualquer'
const PASSO_DO_HORARIO = 3
const VOLTA_AO_HORARIO = new Set(['HORARIO_INDISPONIVEL', 'AGENDAMENTO_SOBREPOSTO_CONTA'])

export interface ParametrosDoNovo {
  unidadeId: number
  unidadeNome: string
  dataInicial: string
  encaixe: boolean
  barbeiroId?: string
  hora?: string
  aoCriar: () => void
}

function somar(valores: string[]): string {
  const centavos = valores.reduce((s, v) => s + Math.round(Number(v) * 100), 0)
  return (centavos / 100).toFixed(2)
}

/**
 * Quanto o cliente paga num barbeiro pelos serviços que não são cobertos pela assinatura.
 * Undefined se algum desses serviços não tem preço nesse barbeiro.
 */
export function somaDaParteAvulsa(
  servicoIdsPagos: number[],
  precosDoBarbeiro: { servicoId?: number; preco?: string }[] | undefined,
): string | undefined {
  const valores: string[] = []
  for (const id of servicoIdsPagos) {
    const preco = precosDoBarbeiro?.find((s) => s.servicoId === id)?.preco
    if (preco == null) return undefined
    valores.push(preco)
  }
  return somar(valores)
}

/**
 * Horários do encaixe: toda a grade de 15 min dentro do funcionamento; o que toca agendamento ativo
 * do barbeiro fica indisponível, e o que sai da jornada ou toca bloqueio pede confirmação.
 */
export function horariosDoEncaixe(
  funcionamento: { inicio: string; fim: string }[],
  expediente: { inicio: string; fim: string }[],
  bloqueios: { inicio: string; fim: string }[],
  ocupados: { inicio: string; fim: string }[],
  duracao: number,
): OpcaoDeHorario[] {
  const dentro = (faixas: { inicio: string; fim: string }[], de: number, ate: number) =>
    faixas.some((f) => emMinutos(f.inicio) <= de && ate <= emMinutos(f.fim))
  const toca = (faixas: { inicio: string; fim: string }[], de: number, ate: number) =>
    faixas.some((f) => emMinutos(f.inicio) < ate && de < emMinutos(f.fim))
  const opcoes: OpcaoDeHorario[] = []
  for (const f of funcionamento) {
    for (let m = emMinutos(f.inicio); m + duracao <= emMinutos(f.fim); m += 15) {
      const fim = m + duracao
      const hora = paraHora(m)
      if (toca(ocupados, m, fim)) opcoes.push({ hora, estado: 'indisponivel' })
      else if (!dentro(expediente, m, fim))
        opcoes.push({ hora, estado: 'encaixe', dica: t.foraDaJornada })
      else if (toca(bloqueios, m, fim)) opcoes.push({ hora, estado: 'encaixe', dica: t.bloqueado })
      else opcoes.push({ hora, estado: 'livre' })
    }
  }
  return opcoes
}

export function useNovoAgendamentoVM(p: ParametrosDoNovo) {
  // 1. Cliente
  const [busca, setBusca] = useState('')
  const [cliente, setCliente] = useState<ClienteVisto | null>(null)
  const [cadastroAberto, setCadastroAberto] = useState(false)
  const [novoCliente, setNovoCliente] = useState({ nome: '', telefone: '' })
  const clientes = useBuscaDeClientes(cliente ? '' : busca)
  const cadastrar = useCadastrarCliente()

  // 2 a 4
  const [servicoIds, setServicoIds] = useState<number[]>([])
  const [barbeiro, setBarbeiro] = useState(p.barbeiroId ?? (p.encaixe ? '' : QUALQUER_UM))
  const [data, setData] = useState(p.dataInicial)
  const [hora, setHora] = useState<string | null>(p.hora ?? null)
  // Celular: passo atual (0 = cliente … 4 = resumo). O 409 volta ao horário (passo 3).
  const [passo, setPasso] = useState(0)
  const [confirmoEncaixe, setConfirmoEncaixe] = useState(false)
  const [pedeConfirmacao, setPedeConfirmacao] = useState(false)
  const [avulso, setAvulso] = useState(false)
  // "Avulso" vale para o limite do plano de um cliente: trocar de cliente desfaz a escolha.
  const usarCliente = (c: ClienteVisto | null) => {
    setCliente(c)
    setAvulso(false)
  }
  const [chave, setChave] = useState(() => ({ uuid: crypto.randomUUID(), pedido: '' }))

  const servicos = useServicos(false)
  const barbeirosDaUnidade = useBarbeiros(p.unidadeId)
  const criar = useCriarAgendamento()
  // Só id numérico: "Qualquer um" e colunas sem barbeiro não viram barbeiroId.
  const barbeiroId = /^\d+$/.test(barbeiro) ? Number(barbeiro) : undefined

  const filtro = { unidadeId: p.unidadeId, data, servicoIds, clienteId: cliente?.id }
  const geral = useDisponibilidade(servicoIds.length ? filtro : null)
  const doBarbeiro = useDisponibilidade(
    servicoIds.length && barbeiroId && !p.encaixe ? { ...filtro, barbeiroId } : null,
  )
  const grade = useGradeDoDia(p.encaixe ? p.unidadeId : null, data)
  const dia = useAgendaDoDia(p.encaixe ? p.unidadeId : null, data)

  const escolhidos = (servicos.data ?? []).filter((s) => servicoIds.includes(s.id ?? 0))
  const duracao = escolhidos.reduce((s, x) => s + (x.duracaoMinutos ?? 0), 0)
  const cobertura = geral.data?.cobertura
  const limiteAtingido = cobertura?.limiteAtingido === true

  // Estado de cada horário antes da escolha (o encaixe precisa saber se pede confirmação).
  const opcoesDeHorario: OpcaoDeHorario[] = (() => {
    if (p.encaixe) {
      if (!barbeiroId || !grade.data || !dia.data || duracao === 0) return []
      const coluna = grade.data.barbeiros?.find((b) => b.id === barbeiroId)
      const ocupados = dia.data
        .filter((a) => a.barbeiroId === barbeiroId && a.status === 'AGENDADO')
        .map((a) => ({ inicio: formatarHora(a.inicio ?? ''), fim: formatarHora(a.fim ?? '') }))
      return horariosDoEncaixe(
        (grade.data.funcionamento ?? []).map((f) => ({ inicio: f.inicio ?? '', fim: f.fim ?? '' })),
        (coluna?.expediente ?? []).map((f) => ({ inicio: f.inicio ?? '', fim: f.fim ?? '' })),
        (coluna?.bloqueios ?? []).map((b) => ({
          inicio: formatarHora(b.inicio ?? ''),
          fim: formatarHora(b.fim ?? ''),
        })),
        ocupados,
        duracao,
      )
    }
    const fonte = barbeiroId ? doBarbeiro.data : geral.data
    return (fonte?.horarios ?? []).map((h) => ({
      hora: formatarHora(h.inicio ?? ''),
      estado: 'livre' as const,
    }))
  })()
  const horarios = opcoesDeHorario.map((h) =>
    h.hora === hora ? { ...h, estado: 'selecionado' as const } : h,
  )
  const horarioEscolhido = opcoesDeHorario.find((h) => h.hora === hora)

  const precoDoServico = (servicoId: number): string | undefined =>
    barbeirosDaUnidade.data
      ?.find((b) => b.id === barbeiroId)
      ?.servicos?.find((s) => s.servicoId === servicoId)?.preco

  // No limite do plano a assinatura não pode ser usada: nenhum serviço conta como coberto.
  const coberto = (servicoId: number) =>
    !avulso &&
    !limiteAtingido &&
    cobertura?.servicos?.some((s) => s.servicoId === servicoId && s.coberto) === true

  const nomeDoBarbeiro = barbeiroId
    ? (geral.data?.barbeiros?.find((b) => b.id === barbeiroId)?.nome ??
      barbeirosDaUnidade.data?.find((b) => b.id === barbeiroId)?.nome ??
      '')
    : textos.novoAg.qualquerUm

  const itens = escolhidos.map((s) => {
    const estaCoberto = coberto(s.id ?? 0)
    const preco = precoDoServico(s.id ?? 0)
    return {
      rotulo: barbeiroId ? `${s.nome} · ${nomeDoBarbeiro}` : (s.nome ?? ''),
      detalhe: estaCoberto ? t.coberto : t.avulso,
      coberto: estaCoberto,
      valor: estaCoberto ? formatarDinheiro('0.00') : preco ? formatarDinheiro(preco) : '—',
      precoAvulso: estaCoberto ? '0.00' : preco,
    }
  })
  // "Cobertos" são os serviços que coberto() aprova; "pagos" são os outros.
  const idsCobertos = escolhidos.filter((s) => coberto(s.id ?? 0)).map((s) => s.id ?? 0)
  const nomesCobertos = escolhidos.filter((s) => coberto(s.id ?? 0)).map((s) => s.nome ?? '')
  const idsPagos = escolhidos.filter((s) => !coberto(s.id ?? 0)).map((s) => s.id ?? 0)
  const todosCobertos = escolhidos.length > 0 && idsPagos.length === 0
  const misto = idsCobertos.length > 0 && idsPagos.length > 0

  const precosDoBarbeiro = (id: number) =>
    barbeirosDaUnidade.data?.find((b) => b.id === id)?.servicos
  const valorDoBarbeiro = (id: number, precoInteiro: string | undefined) => {
    if (todosCobertos) return { valor: t.cobertoPelaAssinatura, detalheDoValor: undefined }
    if (misto) {
      const soma = somaDaParteAvulsa(idsPagos, precosDoBarbeiro(id))
      return {
        valor: soma ? formatarDinheiro(soma) : '',
        detalheDoValor: t.servicosCobertos(nomesCobertos),
      }
    }
    return { valor: precoInteiro ? formatarDinheiro(precoInteiro) : '', detalheDoValor: undefined }
  }

  const horarioNaDisponibilidade = geral.data?.horarios?.find(
    (h) => formatarHora(h.inicio ?? '') === hora,
  )
  const aPartirDe = horarioNaDisponibilidade?.aPartirDe
  // Caso misto em "Qualquer um": o menor valor pago entre os barbeiros informados.
  const menorParteAvulsa = (barbeiroIds: number[]) => {
    const somas = barbeiroIds
      .map((id) => somaDaParteAvulsa(idsPagos, precosDoBarbeiro(id)))
      .filter((v): v is string => v !== undefined)
      .map(Number)
    return somas.length ? Math.min(...somas).toFixed(2) : undefined
  }
  // No passo do barbeiro ainda não há horário: valem todos os que atendem os serviços.
  const menorParteDeTodos = menorParteAvulsa((geral.data?.barbeiros ?? []).map((b) => b.id ?? 0))
  // No resumo, com horário escolhido, só valem os barbeiros livres nele.
  const menorParteNoHorario = horarioNaDisponibilidade
    ? menorParteAvulsa(horarioNaDisponibilidade.barbeiroIds ?? [])
    : menorParteDeTodos
  const total = barbeiroId
    ? itens.every((i) => i.precoAvulso != null)
      ? formatarDinheiro(somar(itens.map((i) => i.precoAvulso ?? '0')))
      : '—'
    : todosCobertos
      ? formatarDinheiro('0.00')
      : misto
        ? menorParteNoHorario
          ? t.aPartirDe(formatarDinheiro(menorParteNoHorario))
          : '—'
        : aPartirDe
          ? t.aPartirDe(formatarDinheiro(aPartirDe))
          : '—'

  const pedido =
    cliente && servicoIds.length && hora && (barbeiroId || !p.encaixe)
      ? {
          unidadeId: p.unidadeId,
          servicoIds,
          barbeiroId,
          clienteId: cliente.id ?? 0,
          inicio: instanteEmSaoPaulo(data, hora),
          encaixe: p.encaixe,
          confirmoEncaixe: p.encaixe && confirmoEncaixe,
          avulso,
        }
      : null

  const precisaConfirmar = pedeConfirmacao || horarioEscolhido?.estado === 'encaixe'
  const podeConfirmar =
    pedido != null && (!limiteAtingido || avulso) && (!precisaConfirmar || confirmoEncaixe)

  const mudarHorario = (nova: string | null) => {
    setHora(nova)
    setConfirmoEncaixe(false)
    setPedeConfirmacao(false)
  }

  async function confirmar() {
    if (!pedido) return
    // Mesma chave para o mesmo pedido (repetição segura); pedido diferente, chave nova.
    const assinatura = JSON.stringify(pedido)
    let uuid = chave.uuid
    if (chave.pedido && chave.pedido !== assinatura) uuid = crypto.randomUUID()
    setChave({ uuid, pedido: assinatura })
    try {
      await criar.mutateAsync({ dados: pedido, chave: uuid })
      toast.success(t.criado)
      p.aoCriar()
    } catch (erro) {
      const codigo = erro instanceof ErroDaApi ? erro.codigo : null
      if (codigo === 'CONFIRMACAO_NECESSARIA') {
        setPedeConfirmacao(true)
        return
      }
      if (codigo && VOLTA_AO_HORARIO.has(codigo)) {
        setPasso(PASSO_DO_HORARIO)
        mudarHorario(null)
        void geral.refetch()
        void doBarbeiro.refetch()
      }
      const texto = textoDoErro(erro, textos.erros)
      toast.error(texto.titulo, { description: texto.mensagem })
    }
  }

  async function salvarCliente() {
    try {
      const r = await cadastrar.mutateAsync({
        nome: novoCliente.nome.trim(),
        telefone: novoCliente.telefone.trim(),
      })
      usarCliente(r.cliente ?? null)
      setCadastroAberto(false)
      if (r.contaExistente) toast.info(t.clienteExistente)
    } catch (erro) {
      const texto = textoDoErro(erro, textos.erros)
      toast.error(texto.titulo, { description: texto.mensagem })
    }
  }

  const deFora = geral.data?.deFora ?? []
  const valorQualquerUm = (): { valor: string; detalheDoValor?: string } => {
    if (todosCobertos) return { valor: t.cobertoPelaAssinatura }
    if (misto) {
      return {
        valor: menorParteDeTodos ? t.aPartirDe(formatarDinheiro(menorParteDeTodos)) : '',
        detalheDoValor: t.servicosCobertos(nomesCobertos),
      }
    }
    const precos = (geral.data?.barbeiros ?? []).map((b) => Number(b.preco ?? 0))
    return {
      valor: precos.length ? t.aPartirDe(formatarDinheiro(Math.min(...precos).toFixed(2))) : '',
    }
  }
  const opcoesDeBarbeiro: OpcaoDeBarbeiro[] = [
    ...(p.encaixe
      ? []
      : [
          {
            id: QUALQUER_UM,
            nome: textos.novoAg.qualquerUm,
            descricao: t.qualquerUmDescricao,
            ...valorQualquerUm(),
          },
        ]),
    ...(geral.data?.barbeiros ?? []).map((b) => ({
      id: String(b.id),
      nome: b.nome ?? '',
      descricao: t.descricaoDoBarbeiro(b.atendimentosNoDia ?? 0),
      ...valorDoBarbeiro(b.id ?? 0, b.preco),
    })),
  ]

  const ajudaDoHorario =
    servicoIds.length === 0
      ? t.escolhaServicos
      : p.encaixe && !barbeiroId
        ? t.escolhaBarbeiro
        : horarios.length === 0 && !(geral.isPending || doBarbeiro.isFetching)
          ? t.semHorarios
          : p.encaixe
            ? t.ajudaDoEncaixe
            : t.ajudaDoHorario(duracao)

  const fimDoHorario = hora ? paraHora(emMinutos(hora) + duracao) : null

  return {
    titulo: p.encaixe ? textos.encaixe : textos.novoAgendamento,
    subtitulo: t.subtitulo(p.unidadeNome, formatarDataPorExtenso(data)),
    encaixe: p.encaixe,
    // 1
    busca,
    setBusca,
    resultados: (clientes.data?.itens ?? []).map((c) => ({
      id: c.id ?? 0,
      nome: c.nome ?? '',
      telefone: formatarTelefone(c.telefone ?? ''),
      escolher: () => {
        usarCliente(c)
        setBusca('')
      },
    })),
    buscando: clientes.isFetching,
    nenhumCliente:
      busca.trim().length >= BUSCA_MINIMA && clientes.isSuccess && !clientes.data?.itens?.length,
    cliente: cliente
      ? { nome: cliente.nome ?? '', detalhe: formatarTelefone(cliente.telefone ?? '') }
      : null,
    trocarCliente: () => usarCliente(null),
    cadastroAberto,
    abrirCadastro: () => {
      setCadastroAberto(true)
      setNovoCliente({
        nome: /\d/.test(busca) ? '' : busca,
        telefone: /\d/.test(busca) ? busca : '',
      })
    },
    fecharCadastro: () => setCadastroAberto(false),
    novoCliente,
    setNovoCliente,
    salvarCliente,
    salvandoCliente: cadastrar.isPending,
    // 2
    servicos: (servicos.data ?? []).map((s) => ({
      id: String(s.id),
      rotulo: `${s.nome} · ${s.duracaoMinutos} min`,
      marcado: servicoIds.includes(s.id ?? 0),
    })),
    marcarServico: (id: string) => {
      const n = Number(id)
      setServicoIds((atual) => (atual.includes(n) ? atual.filter((x) => x !== n) : [...atual, n]))
      mudarHorario(null)
    },
    duracaoTotal: t.duracao(duracao),
    // 3
    barbeiros: opcoesDeBarbeiro,
    barbeiroSelecionado: barbeiro,
    escolherBarbeiro: (id: string) => {
      setBarbeiro(id)
      mudarHorario(null)
    },
    quemFicouDeFora: deFora.length ? t.deFora(deFora.map((d) => d.nome).join(', ')) : undefined,
    // 4
    data,
    hoje: hojeEmSaoPaulo(),
    mudarData: (nova: string) => {
      if (!nova) return
      setData(nova)
      mudarHorario(null)
    },
    horarios,
    escolherHorario: (h: string) => mudarHorario(h),
    ajudaDoHorario,
    precisaConfirmar,
    confirmoEncaixe,
    setConfirmoEncaixe,
    limiteAtingido,
    avulso,
    setAvulso,
    // 5
    resumo: {
      titulo:
        hora && fimDoHorario
          ? `${formatarDataPorExtenso(data)} · ${hora}–${fimDoHorario} · ${nomeDoBarbeiro}`
          : t.escolhaOHorario,
      itens: itens.map(({ precoAvulso: _, ...i }) => i),
      total,
    },
    podeConfirmar,
    passo,
    setPasso,
    passosCompletos: [
      cliente != null,
      servicoIds.length > 0,
      p.encaixe ? barbeiroId != null : barbeiro !== '',
      hora != null && (!limiteAtingido || avulso) && (!precisaConfirmar || confirmoEncaixe),
      podeConfirmar,
    ],
    confirmando: criar.isPending,
    confirmar,
  }
}

export type NovoAgendamentoVM = ReturnType<typeof useNovoAgendamentoVM>
