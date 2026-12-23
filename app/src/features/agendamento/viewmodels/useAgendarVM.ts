import type { Esquemas } from '@bladeflow/api-client'
import { ErroDaApi, textoDoErro } from '@bladeflow/api-client'
import {
  dataCivilEmSaoPaulo,
  formatarDataPorExtenso,
  formatarDiaCurto,
  formatarDinheiro,
  formatarHora,
  iniciais,
  menorValor,
  somaDaParteAvulsa,
  somarDias,
  somarMeses,
} from '@bladeflow/dominio'
import { randomUUID } from 'expo-crypto'
import { useRouter } from 'expo-router'
import { useState } from 'react'

import { useHojeEmSaoPaulo } from '@/lib/useHojeEmSaoPaulo'
import {
  useBarbeiros,
  useCriarAgendamento,
  useDisponibilidade,
  useServicos,
  useUnidades,
  type Agendamento,
} from '../model/agendamento'
import { errosDoAgendamento, textos } from '../textos'

const t = textos.agendar
export const QUALQUER_UM = 'qualquer' as const
export const PASSOS = t.passos.length

const PASSO = { unidade: 0, servicos: 1, horario: 2, resumo: 3 } as const
/** Erros da criação que pedem outra escolha, e o passo em que ela é feita. */
const VOLTAR_PARA: Record<string, number> = {
  HORARIO_INDISPONIVEL: PASSO.horario,
  AGENDAMENTO_SOBREPOSTO_CONTA: PASSO.horario,
  ANTECEDENCIA_INSUFICIENTE: PASSO.horario,
  FORA_DO_HORIZONTE: PASSO.horario,
  BARBEIRO_INDISPONIVEL: PASSO.horario,
  SERVICO_INATIVO: PASSO.servicos,
}

function frase(erro: unknown): string {
  const texto = textoDoErro(erro, errosDoAgendamento)
  return texto.mensagem ? `${texto.titulo} ${texto.mensagem}` : texto.titulo
}

/** Os dias que dá para agendar: de hoje até hoje + 1 mês, em São Paulo (SPEC 4.1). */
export function diasParaAgendar(hoje: string): string[] {
  const ultimo = somarMeses(hoje, 1)
  const dias: string[] = []
  for (let d = hoje; d <= ultimo; d = somarDias(d, 1)) dias.push(d)
  return dias
}

export function useAgendarVM() {
  const roteador = useRouter()
  const [passo, setPasso] = useState<number>(PASSO.unidade)
  const [unidadeId, setUnidadeId] = useState<number | null>(null)
  const [servicoIds, setServicoIds] = useState<number[]>([])
  const [barbeiro, setBarbeiro] = useState<number | typeof QUALQUER_UM | null>(null)
  const hoje = useHojeEmSaoPaulo()
  const [dataEscolhida, setData] = useState(hoje)
  const [inicioEscolhido, setInicio] = useState<string | null>(null)
  // Se o dia virou com a tela aberta, um dia que ficou no passado volta para hoje, e o
  // horário escolhido nele deixa de valer.
  const diaPassou = dataEscolhida < hoje
  const data = diaPassou ? hoje : dataEscolhida
  const inicio = diaPassou ? null : inicioEscolhido
  const [erro, setErro] = useState<string | null>(null)
  const [criado, setCriado] = useState<Agendamento | null>(null)
  // Idempotency-Key: a mesma enquanto o pedido é o mesmo (novas tentativas), outra se ele muda.
  const [chave, setChave] = useState(() => ({ uuid: randomUUID(), pedido: '' }))

  const unidades = useUnidades()
  const servicosAtivos = useServicos()
  const barbeirosDaUnidade = useBarbeiros(unidadeId)
  const criar = useCriarAgendamento()

  const barbeiroId = typeof barbeiro === 'number' ? barbeiro : undefined
  const disponibilidade = useDisponibilidade(
    unidadeId !== null && servicoIds.length > 0 && barbeiro !== null && passo >= PASSO.horario
      ? { unidadeId, data, servicoIds, barbeiroId }
      : null,
  )

  const listaDeUnidades = (unidades.data ?? []).filter((u) => u.ativa !== false)
  const unidade = listaDeUnidades.find((u) => u.id === unidadeId)
  const barbeiros = barbeirosDaUnidade.data ?? []

  // Serviços que algum barbeiro da unidade faz, entre os ativos, com o menor preço.
  const idsAtivos = new Set((servicosAtivos.data ?? []).map((s) => s.id))
  const porServico = new Map<
    number,
    { id: number; nome: string; duracao: number; precos: string[] }
  >()
  for (const b of barbeiros) {
    for (const s of b.servicos ?? []) {
      if (s.servicoId == null || !idsAtivos.has(s.servicoId)) continue
      const atual = porServico.get(s.servicoId) ?? {
        id: s.servicoId,
        nome: s.nome ?? '',
        duracao: s.duracaoMinutos ?? 0,
        precos: [],
      }
      if (s.preco) atual.precos.push(s.preco)
      porServico.set(s.servicoId, atual)
    }
  }
  const servicos = [...porServico.values()]
    .sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR'))
    .map((s) => {
      const menor = menorValor(s.precos)
      return {
        id: s.id,
        nome: s.nome,
        detalhe: [
          t.servicos.duracao(s.duracao),
          menor ? textos.agendar.resumo.aPartirDe(formatarDinheiro(menor)) : null,
        ]
          .filter(Boolean)
          .join(' · '),
        selecionado: servicoIds.includes(s.id),
      }
    })
  const escolhidos = servicoIds
    .map((id) => porServico.get(id))
    .filter((s): s is NonNullable<typeof s> => s !== undefined)

  // Barbeiros que fazem todos os serviços escolhidos, com a soma dos preços deles.
  const aptos = barbeiros
    .filter((b) => servicoIds.every((id) => b.servicos?.some((s) => s.servicoId === id)))
    .map((b) => ({
      id: b.id ?? 0,
      nome: b.nome ?? '',
      preco: somaDaParteAvulsa(servicoIds, b.servicos),
    }))
  const menorDosAptos = menorValor(aptos.map((b) => b.preco))
  const opcoesDeBarbeiro =
    aptos.length === 0
      ? []
      : [
          {
            id: QUALQUER_UM,
            nome: t.barbeiro.qualquerUm,
            iniciais: null,
            preco: menorDosAptos ? t.resumo.aPartirDe(formatarDinheiro(menorDosAptos)) : '',
            selecionado: barbeiro === QUALQUER_UM,
          },
          ...aptos.map((b) => ({
            id: b.id,
            nome: b.nome,
            iniciais: iniciais(b.nome),
            preco: b.preco ? formatarDinheiro(b.preco) : '',
            selecionado: barbeiro === b.id,
          })),
        ]

  const dias = diasParaAgendar(hoje).map((d) => ({
    data: d,
    rotulo: formatarDiaCurto(d),
    selecionado: d === data,
  }))
  const horarios = (disponibilidade.data?.horarios ?? []).map((h) => ({
    inicio: h.inicio ?? '',
    hora: formatarHora(h.inicio ?? ''),
    selecionado: h.inicio === inicio,
  }))
  const horarioEscolhido = disponibilidade.data?.horarios?.find((h) => h.inicio === inicio)

  // Cobertura da assinatura no dia escolhido (a API manda para o cliente do app).
  const cobertura = disponibilidade.data?.cobertura
  const cobertos = escolhidos.filter((s) =>
    cobertura?.servicos?.some((c) => c.servicoId === s.id && c.coberto),
  )
  const semCredito = cobertos.filter((s) =>
    cobertura?.servicos?.some((c) => c.servicoId === s.id && c.disponivel === 0),
  )
  const limiteAtingido = cobertura?.limiteAtingido === true && cobertos.length > 0
  const idsPagos = escolhidos.filter((s) => !cobertos.includes(s)).map((s) => s.id)
  const precosDe = (id: number) => barbeiros.find((b) => b.id === id)?.servicos
  const aPagar =
    barbeiroId !== undefined
      ? somaDaParteAvulsa(idsPagos, precosDe(barbeiroId))
      : menorValor(
          (horarioEscolhido?.barbeiroIds ?? []).map((id) =>
            somaDaParteAvulsa(idsPagos, precosDe(id)),
          ),
        )
  const nomeDoBarbeiro =
    barbeiroId !== undefined
      ? (aptos.find((b) => b.id === barbeiroId)?.nome ?? '')
      : t.resumo.qualquerUm

  const bloqueio = limiteAtingido
    ? t.resumo.limiteAtingido
    : semCredito.length > 0
      ? t.resumo.semCredito(semCredito.map((s) => s.nome).join(' e '))
      : null

  const resumo = {
    unidade: unidade?.nome ?? '',
    quando: inicio ? `${formatarDataPorExtenso(data)}, ${formatarHora(inicio)}` : '',
    barbeiro: nomeDoBarbeiro,
    itens: escolhidos.map((s) => {
      const coberto = cobertos.includes(s)
      const preco =
        barbeiroId !== undefined
          ? precosDe(barbeiroId)?.find((p) => p.servicoId === s.id)?.preco
          : undefined
      return {
        id: s.id,
        nome: s.nome,
        valor: coberto ? t.resumo.coberto : preco ? formatarDinheiro(preco) : '',
      }
    }),
    total: aPagar
      ? barbeiroId !== undefined
        ? formatarDinheiro(aPagar)
        : t.resumo.aPartirDe(formatarDinheiro(aPagar))
      : '',
    bloqueio,
  }

  const irPara = (novo: number) => {
    setErro(null)
    setPasso(novo)
  }

  const confirmar = async () => {
    if (unidadeId === null || !inicio || bloqueio) return
    setErro(null)
    const pedido: Esquemas['AgendamentoRequest'] = { unidadeId, servicoIds, barbeiroId, inicio }
    const texto = JSON.stringify(pedido)
    const uuid = chave.pedido === '' || chave.pedido === texto ? chave.uuid : randomUUID()
    setChave({ uuid, pedido: texto })
    try {
      setCriado(await criar.mutateAsync({ pedido, chave: uuid }))
    } catch (e) {
      const codigo = e instanceof ErroDaApi ? e.codigo : null
      const destino = codigo ? VOLTAR_PARA[codigo] : undefined
      if (destino !== undefined) {
        if (destino <= PASSO.horario) setInicio(null)
        setPasso(destino)
        void disponibilidade.refetch()
      }
      setErro(frase(e))
    }
  }

  return {
    passo,
    totalDePassos: PASSOS,
    erro,
    criado: criado
      ? {
          unidade: criado.unidadeNome ?? '',
          barbeiro: criado.barbeiroNome ?? '',
          quando: criado.inicio
            ? `${formatarDataPorExtenso(dataCivilEmSaoPaulo(criado.inicio))}, ${formatarHora(criado.inicio)}`
            : '',
          servicos: (criado.itens ?? []).map((i) => i.nome ?? '').join(' e '),
          aPagar: criado.valorDevido ? formatarDinheiro(criado.valorDevido) : '',
        }
      : null,
    unidades: {
      carregando: unidades.isPending,
      erroAoCarregar: unidades.isError,
      recarregar: () => void unidades.refetch(),
      lista: listaDeUnidades.map((u) => ({
        id: u.id ?? 0,
        nome: u.nome ?? '',
        detalhe: u.endereco ?? '',
        selecionado: u.id === unidadeId,
      })),
      escolher: (id: number) => {
        if (id !== unidadeId) {
          setUnidadeId(id)
          setServicoIds([])
          setBarbeiro(null)
          setInicio(null)
        }
        irPara(PASSO.servicos)
      },
    },
    servicos: {
      carregando: barbeirosDaUnidade.isPending || servicosAtivos.isPending,
      erroAoCarregar: barbeirosDaUnidade.isError || servicosAtivos.isError,
      recarregar: () => {
        void barbeirosDaUnidade.refetch()
        void servicosAtivos.refetch()
      },
      lista: servicos,
      alternar: (id: number) => {
        setServicoIds((atuais) =>
          atuais.includes(id) ? atuais.filter((x) => x !== id) : [...atuais, id],
        )
        setBarbeiro(null)
        setInicio(null)
      },
      podeContinuar: servicoIds.length > 0,
      // "Qualquer um" já vem escolhido, para os horários aparecerem de cara.
      continuar: () => {
        if (barbeiro === null) setBarbeiro(QUALQUER_UM)
        irPara(PASSO.horario)
      },
    },
    barbeiros: {
      lista: opcoesDeBarbeiro,
      escolher: (id: number | typeof QUALQUER_UM) => {
        if (id !== barbeiro) {
          setBarbeiro(id)
          setInicio(null)
        }
        setErro(null)
      },
    },
    horario: {
      dias,
      escolherDia: (d: string) => {
        setData(d)
        setInicio(null)
      },
      carregando: disponibilidade.isPending || disponibilidade.isPlaceholderData,
      erroAoCarregar: disponibilidade.isError,
      lista: horarios,
      escolher: (novo: string) => {
        setInicio(novo)
        irPara(PASSO.resumo)
      },
    },
    resumo,
    confirmar: () => void confirmar(),
    confirmando: criar.isPending,
    voltar: () => (passo === PASSO.unidade || criado ? roteador.back() : irPara(passo - 1)),
    fechar: () => roteador.back(),
  }
}

export type AgendarVM = ReturnType<typeof useAgendarVM>
