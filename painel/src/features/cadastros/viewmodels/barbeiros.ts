import { zodResolver } from '@hookform/resolvers/zod'
import { useMemo, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { z } from 'zod'
import {
  formatarDataHora,
  instanteEmSaoPaulo,
  paraTextoDeValor,
  paraValorDaApi,
} from '@bladeflow/dominio'
import { useBarbeiros, useServicos, useUnidades } from '@/shared/model/catalogo'
import {
  buscarPreviaDaInativacao,
  buscarPreviaDaJornada,
  buscarPreviaDaRealocacao,
  buscarPreviaDoBloqueio,
  useApagarBloqueio,
  useAtivacaoDoBarbeiro,
  useBarbeiro,
  useBloquear,
  useCriarBarbeiro,
  useDefinirJornada,
  useDefinirServicosDoBarbeiro,
  useRealocarBarbeiro,
} from '../model/cadastros'
import { minutos, naGrade } from '../model/semana'
import { textos } from '../textos'
import { useConfirmacaoDaAgendaFutura } from './agendaFutura'
import {
  avisarErro,
  erroDaSemanaDaApi,
  mostrarErroNoFormulario,
  useEdicaoDeSemanaVM,
} from './comum'

const v = textos.validacao
const t = textos.barbeiros

// Lista

export function useBarbeirosVM() {
  const [parametros] = useSearchParams()
  const unidadeDaUrl = parametros.get('unidade')
  const unidadeId = unidadeDaUrl ? Number(unidadeDaUrl) : null
  const [mostrarInativos, setMostrarInativos] = useState(false)
  const consulta = useBarbeiros(unidadeId, mostrarInativos)
  const unidades = useUnidades(true)
  const [novoAberto, setNovoAberto] = useState(false)
  const nomeDaUnidade = (id: number | undefined) =>
    unidades.data?.find((u) => u.id === id)?.nome ?? ''

  return {
    unidadeDaUrl,
    linhas: (consulta.data ?? []).map((b) => ({
      id: b.id ?? 0,
      nome: b.nome ?? '',
      unidade: nomeDaUnidade(b.unidadeId),
      servicos:
        (b.servicos ?? []).length === 0
          ? t.nenhumServico
          : (b.servicos ?? []).map((s) => s.nome).join(', '),
      ativo: b.ativo ?? true,
      link: `/cadastros/barbeiros/${b.id}${unidadeDaUrl ? `?unidade=${unidadeDaUrl}` : ''}`,
    })),
    carregando: consulta.isPending,
    erro: consulta.isError,
    mostrarInativos,
    setMostrarInativos,
    novoAberto,
    abrirNovo: () => setNovoAberto(true),
    fecharNovo: () => setNovoAberto(false),
  }
}

export type BarbeirosVM = ReturnType<typeof useBarbeirosVM>

// Novo barbeiro

export const schemaDoNovoBarbeiro = z.object({
  nome: z.string().trim().min(1, v.obrigatorio).max(120, v.ate(120)),
  telefone: z
    .string()
    .trim()
    .refine((tel) => /^\+?\d{10,13}$/.test(tel.replace(/[\s()-]/g, '')), v.telefone),
  unidadeId: z.string().min(1, v.unidade),
})

export type DadosDoNovoBarbeiro = z.infer<typeof schemaDoNovoBarbeiro>

export interface BarbeiroCriado {
  id: number
  contaExistente: boolean
}

export function useNovoBarbeiroVM(unidadeSugerida: string | null) {
  const criar = useCriarBarbeiro()
  const unidades = useUnidades()
  const [criado, setCriado] = useState<BarbeiroCriado | null>(null)
  const form = useForm<DadosDoNovoBarbeiro>({
    resolver: zodResolver(schemaDoNovoBarbeiro),
    defaultValues: { nome: '', telefone: '', unidadeId: unidadeSugerida ?? '' },
  })

  const salvar = form.handleSubmit(async (dados) => {
    try {
      const resposta = await criar.mutateAsync({
        nome: dados.nome,
        telefone: dados.telefone,
        unidadeId: Number(dados.unidadeId),
      })
      setCriado({ id: resposta.id ?? 0, contaExistente: resposta.contaExistente === true })
      toast.success(t.criado)
    } catch (erro) {
      mostrarErroNoFormulario(form, erro, ['nome', 'telefone', 'unidadeId'])
    }
  })

  return {
    form,
    unidades: (unidades.data ?? []).map((u) => ({ id: String(u.id), nome: u.nome ?? '' })),
    salvar,
    salvando: form.formState.isSubmitting,
    criado,
  }
}

export type NovoBarbeiroVM = ReturnType<typeof useNovoBarbeiroVM>

// Detalhe

export interface ServicoEditavel {
  servicoId: number
  nome: string
  duracao: string
  marcado: boolean
  preco: string
  erro: string | null
}

const schemaDoBloqueio = z
  .object({
    inicioData: z.string().min(1, v.data),
    inicioHora: z.string().min(1, v.hora).refine(naGrade, v.grade),
    fimData: z.string().min(1, v.data),
    fimHora: z.string().min(1, v.hora).refine(naGrade, v.grade),
    motivo: z.string().trim().min(1, v.obrigatorio).max(120, v.ate(120)),
  })
  .superRefine((d, ctx) => {
    const inicio = `${d.inicioData} ${d.inicioHora}`
    const fim = `${d.fimData} ${d.fimHora}`
    if (d.inicioData && d.fimData && minutos(d.inicioHora) !== null && fim <= inicio) {
      ctx.addIssue({ code: 'custom', path: ['fimHora'], message: v.fimDepois })
    }
  })

export type DadosDoBloqueio = z.infer<typeof schemaDoBloqueio>

export function useDetalheDoBarbeiroVM(id: number) {
  const consulta = useBarbeiro(id)
  const servicos = useServicos()
  const unidades = useUnidades()
  const definirServicos = useDefinirServicosDoBarbeiro()
  const definirJornada = useDefinirJornada()
  const realocar = useRealocarBarbeiro()
  const ativacao = useAtivacaoDoBarbeiro()
  const bloquear = useBloquear()
  const apagarBloqueio = useApagarBloqueio()
  const confirmacao = useConfirmacaoDaAgendaFutura()

  const barbeiro = consulta.data?.barbeiro
  const ativo = barbeiro?.ativo ?? true
  const semana = useEdicaoDeSemanaVM(consulta.data?.jornada)

  // Serviços e preços: todos os serviços ativos, marcados os que o barbeiro faz.
  const inicial = useMemo<ServicoEditavel[]>(() => {
    const doBarbeiro = new Map((barbeiro?.servicos ?? []).map((s) => [s.servicoId, s]))
    return (servicos.data ?? []).map((s) => {
      const dele = doBarbeiro.get(s.id)
      return {
        servicoId: s.id ?? 0,
        nome: s.nome ?? '',
        duracao: textos.servicos.minutos(s.duracaoMinutos ?? 0),
        marcado: dele !== undefined,
        preco: paraTextoDeValor(dele?.preco ?? s.precoReferencia ?? ''),
        erro: null,
      }
    })
  }, [barbeiro, servicos.data])
  const [listaDeServicos, setListaDeServicos] = useState<ServicoEditavel[]>(inicial)
  // Dados novos da API substituem a edição local (ajuste de estado durante o render).
  const [origem, setOrigem] = useState(inicial)
  if (origem !== inicial) {
    setOrigem(inicial)
    setListaDeServicos(inicial)
  }
  const [salvandoServicos, setSalvandoServicos] = useState(false)

  const [unidadeNova, setUnidadeNova] = useState('')
  const formBloqueio = useForm<DadosDoBloqueio>({
    resolver: zodResolver(schemaDoBloqueio),
    defaultValues: { inicioData: '', inicioHora: '', fimData: '', fimHora: '', motivo: '' },
  })

  const unidadeAtual = unidades.data?.find((u) => u.id === barbeiro?.unidadeId)
  const outrasUnidades = (unidades.data ?? [])
    .filter((u) => u.id !== barbeiro?.unidadeId)
    .map((u) => ({ id: String(u.id), nome: u.nome ?? '' }))
  const nomeDaUnidadeNova = outrasUnidades.find((u) => u.id === unidadeNova)?.nome ?? ''

  return {
    carregando: consulta.isPending,
    erro: consulta.isError,
    nome: barbeiro?.nome ?? '',
    unidade: unidadeAtual?.nome ?? '',
    ativo,

    servicos: listaDeServicos,
    marcarServico: (servicoId: number, marcado: boolean) =>
      setListaDeServicos((atual) =>
        atual.map((s) => (s.servicoId === servicoId ? { ...s, marcado, erro: null } : s)),
      ),
    mudarPreco: (servicoId: number, preco: string) =>
      setListaDeServicos((atual) =>
        atual.map((s) => (s.servicoId === servicoId ? { ...s, preco, erro: null } : s)),
      ),
    salvandoServicos,
    salvarServicos: async () => {
      const comErro = listaDeServicos.map((s) => ({
        ...s,
        erro: s.marcado && paraValorDaApi(s.preco) === null ? t.erroPreco : null,
      }))
      setListaDeServicos(comErro)
      if (comErro.some((s) => s.erro)) return
      setSalvandoServicos(true)
      try {
        await definirServicos.mutateAsync({
          id,
          precos: comErro
            .filter((s) => s.marcado)
            .map((s) => ({ servicoId: s.servicoId, preco: paraValorDaApi(s.preco) ?? s.preco })),
        })
        toast.success(t.servicosSalvos)
      } catch (erro) {
        avisarErro(erro)
      } finally {
        setSalvandoServicos(false)
      }
    },

    semana,
    salvandoJornada: definirJornada.isPending || confirmacao.ocupado,
    salvarJornada: async () => {
      const lista = semana.paraEnvio()
      if (!lista) return
      await confirmacao.iniciar({
        titulo: t.previa.tituloJornada,
        rotuloConfirmar: t.previa.confirmarJornada,
        previa: () => buscarPreviaDaJornada(id, lista),
        aplicar: (idsPrevia) => definirJornada.mutateAsync({ id, semana: lista, idsPrevia }),
        aoAplicar: () => toast.success(t.jornadaSalva),
        aoFalhar: (erro) => semana.setErro(erroDaSemanaDaApi(erro)),
      })
    },

    bloqueios: (consulta.data?.bloqueiosFuturos ?? []).map((b) => ({
      id: b.id ?? 0,
      periodo:
        b.inicio && b.fim ? `${formatarDataHora(b.inicio)} – ${formatarDataHora(b.fim)}` : '',
      motivo: b.motivo ?? '',
    })),
    formBloqueio,
    salvandoBloqueio: formBloqueio.formState.isSubmitting || confirmacao.ocupado,
    criarBloqueio: formBloqueio.handleSubmit(async (d) => {
      const inicio = instanteEmSaoPaulo(d.inicioData, d.inicioHora)
      const fim = instanteEmSaoPaulo(d.fimData, d.fimHora)
      await confirmacao.iniciar({
        titulo: t.previa.tituloBloqueio,
        rotuloConfirmar: t.previa.confirmarBloqueio,
        previa: () => buscarPreviaDoBloqueio(id, inicio, fim),
        aplicar: (idsPrevia) =>
          bloquear.mutateAsync({ id, inicio, fim, motivo: d.motivo, idsPrevia }),
        aoAplicar: () => {
          toast.success(t.bloqueioCriado)
          formBloqueio.reset()
        },
        aoFalhar: (erro) => mostrarErroNoFormulario(formBloqueio, erro, ['motivo']),
      })
    }),
    removerBloqueio: async (bloqueioId: number) => {
      try {
        await apagarBloqueio.mutateAsync(bloqueioId)
        toast.success(t.bloqueioRemovido)
      } catch (erro) {
        avisarErro(erro)
      }
    },

    outrasUnidades,
    unidadeNova,
    setUnidadeNova,
    realocando: realocar.isPending || confirmacao.ocupado,
    realocar: async () => {
      if (!unidadeNova) return
      const unidadeId = Number(unidadeNova)
      await confirmacao.iniciar({
        titulo: t.previa.tituloRealocacao(nomeDaUnidadeNova),
        rotuloConfirmar: t.previa.confirmarRealocacao,
        previa: () => buscarPreviaDaRealocacao(id, unidadeId),
        aplicar: (idsPrevia) => realocar.mutateAsync({ id, unidadeId, idsPrevia }),
        aoAplicar: () => {
          setUnidadeNova('')
          toast.success(t.realocado)
        },
        aoFalhar: avisarErro,
      })
    },

    alternandoSituacao: ativacao.isPending || confirmacao.ocupado,
    alternarSituacao: async () => {
      if (!ativo) {
        // Reativar não afeta agenda: sem prévia.
        try {
          await ativacao.mutateAsync({ id, ativo: true })
          toast.success(t.reativado)
        } catch (erro) {
          avisarErro(erro)
        }
        return
      }
      await confirmacao.iniciar({
        titulo: t.previa.tituloInativacao,
        rotuloConfirmar: t.previa.confirmarInativacao,
        previa: () => buscarPreviaDaInativacao(id),
        aplicar: (idsPrevia) => ativacao.mutateAsync({ id, ativo: false, idsPrevia }),
        aoAplicar: () => toast.success(t.inativado),
        aoFalhar: avisarErro,
      })
    },

    confirmacao,
  }
}

export type DetalheDoBarbeiroVM = ReturnType<typeof useDetalheDoBarbeiroVM>
