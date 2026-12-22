import { zodResolver } from '@hookform/resolvers/zod'
import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { formatarData, formatarTelefone } from '@bladeflow/dominio'
import { useUnidades, type Unidade } from '@/shared/model/catalogo'
import {
  useApagarExcecao,
  useAtivacaoDaUnidade,
  useCriarUnidade,
  useDefinirFuncionamento,
  useEditarUnidade,
  useExcecoes,
  useUnidade,
  useGravarExcecao,
} from '../model/cadastros'
import { naGrade, minutos, resumoDaSemana } from '../model/semana'
import { textos } from '../textos'
import {
  avisarErro,
  erroDaSemanaDaApi,
  mostrarErroNoFormulario,
  useEdicaoDeSemanaVM,
} from './comum'

const v = textos.validacao

const telefone = z
  .string()
  .trim()
  .refine((t) => /^\+?\d{10,13}$/.test(t.replace(/[\s()-]/g, '')), v.telefone)

export const schemaDaUnidade = z.object({
  nome: z.string().trim().min(1, v.obrigatorio).max(80, v.ate(80)),
  endereco: z.string().trim().min(1, v.obrigatorio).max(200, v.ate(200)),
  telefone,
  antecedenciaCancelamentoHoras: z
    .string()
    .trim()
    .regex(/^\d{1,3}$/, v.antecedencia)
    .refine((h) => Number(h) <= 720, v.antecedencia),
})

export type DadosDoFormularioDeUnidade = z.infer<typeof schemaDaUnidade>

const schemaDaExcecao = z
  .object({
    data: z.string().min(1, v.data),
    fechado: z.boolean(),
    abre: z.string(),
    fecha: z.string(),
    motivo: z.string().trim().min(1, v.obrigatorio).max(120, v.ate(120)),
  })
  .superRefine((d, ctx) => {
    if (d.fechado) return
    if (!d.abre || !d.fecha) {
      ctx.addIssue({ code: 'custom', path: ['fecha'], message: v.abreEFecha })
    } else if (!naGrade(d.abre) || !naGrade(d.fecha)) {
      ctx.addIssue({ code: 'custom', path: ['fecha'], message: v.grade })
    } else if ((minutos(d.fecha) ?? 0) <= (minutos(d.abre) ?? 0)) {
      ctx.addIssue({ code: 'custom', path: ['fecha'], message: v.fimDepois })
    }
  })

export type DadosDaExcecao = z.infer<typeof schemaDaExcecao>

/** Tela da lista de unidades, com o painel lateral de criação e edição. */
export function useUnidadesVM() {
  const [mostrarInativas, setMostrarInativas] = useState(false)
  const consulta = useUnidades(mostrarInativas)
  const [painel, setPainel] = useState<{ aberto: boolean; unidadeId: number | null }>({
    aberto: false,
    unidadeId: null,
  })
  const linhas = (consulta.data ?? []).map((u) => ({
    id: u.id ?? 0,
    nome: u.nome ?? '',
    endereco: u.endereco ?? '',
    telefone: formatarTelefone(u.telefone ?? ''),
    funcionamento: resumoDaSemana(u.funcionamento),
    ativa: u.ativa ?? true,
  }))

  return {
    linhas,
    carregando: consulta.isPending,
    erro: consulta.isError,
    mostrarInativas,
    setMostrarInativas,
    painelAberto: painel.aberto,
    unidadeIdEmEdicao: painel.unidadeId,
    abrirNova: () => setPainel({ aberto: true, unidadeId: null }),
    abrirEdicao: (id: number) => setPainel({ aberto: true, unidadeId: id }),
    /** Depois de criar, o painel segue aberto na unidade nova (para as exceções). */
    passarParaEdicao: (id: number) => setPainel({ aberto: true, unidadeId: id }),
    fechar: () => setPainel((p) => ({ ...p, aberto: false })),
  }
}

export type UnidadesVM = ReturnType<typeof useUnidadesVM>

function valoresDe(unidade: Unidade | null): DadosDoFormularioDeUnidade {
  return {
    nome: unidade?.nome ?? '',
    endereco: unidade?.endereco ?? '',
    telefone: formatarTelefone(unidade?.telefone ?? ''),
    antecedenciaCancelamentoHoras: String(unidade?.antecedenciaCancelamentoHoras ?? 24),
  }
}

/** Painel lateral de unidade: dados, semana de funcionamento, exceções e situação. */
export function useEdicaoDeUnidadeVM(
  id: number | null,
  aoCriar: (id: number) => void,
  aoFechar: () => void,
) {
  const detalhe = useUnidade(id)
  const unidade = detalhe.data ?? null
  const criar = useCriarUnidade()
  const editar = useEditarUnidade()
  const definirFuncionamento = useDefinirFuncionamento()
  const ativacao = useAtivacaoDaUnidade()
  const excecoes = useExcecoes(id)
  const gravarExcecao = useGravarExcecao()
  const apagarExcecao = useApagarExcecao()
  const semana = useEdicaoDeSemanaVM(unidade?.funcionamento)

  const form = useForm<DadosDoFormularioDeUnidade>({
    resolver: zodResolver(schemaDaUnidade),
    defaultValues: valoresDe(unidade),
  })
  useEffect(() => form.reset(valoresDe(unidade)), [unidade, form])

  const formExcecao = useForm<DadosDaExcecao>({
    resolver: zodResolver(schemaDaExcecao),
    defaultValues: { data: '', fechado: true, abre: '', fecha: '', motivo: '' },
  })

  const salvar = form.handleSubmit(async (dados) => {
    const listaDaSemana = semana.paraEnvio()
    if (!listaDaSemana) return
    const corpo = {
      ...dados,
      antecedenciaCancelamentoHoras: Number(dados.antecedenciaCancelamentoHoras),
    }
    let unidadeId = id
    try {
      if (unidadeId === null) {
        const criada = await criar.mutateAsync(corpo)
        unidadeId = criada.id ?? null
      } else {
        await editar.mutateAsync({ id: unidadeId, dados: corpo })
      }
    } catch (erro) {
      mostrarErroNoFormulario(form, erro, [
        'nome',
        'endereco',
        'telefone',
        'antecedenciaCancelamentoHoras',
      ])
      return
    }
    if (unidadeId === null) return
    try {
      await definirFuncionamento.mutateAsync({ id: unidadeId, semana: listaDaSemana })
    } catch (erro) {
      semana.setErro(erroDaSemanaDaApi(erro))
      if (id === null) aoCriar(unidadeId)
      return
    }
    toast.success(textos.unidades.salva)
    if (id === null) aoCriar(unidadeId)
    else aoFechar()
  })

  const salvarExcecao = formExcecao.handleSubmit(async (dados) => {
    if (id === null) return
    try {
      await gravarExcecao.mutateAsync({
        unidadeId: id,
        data: dados.data,
        abre: dados.fechado ? undefined : dados.abre,
        fecha: dados.fechado ? undefined : dados.fecha,
        motivo: dados.motivo,
      })
      toast.success(textos.unidades.excecaoSalva)
      formExcecao.reset()
    } catch (erro) {
      mostrarErroNoFormulario(formExcecao, erro, ['data', 'abre', 'fecha', 'motivo'])
    }
  })

  return {
    novo: id === null,
    carregando: id !== null && detalhe.isPending,
    form,
    semana,
    salvar,
    salvando: form.formState.isSubmitting,
    ativa: unidade?.ativa ?? true,
    alternandoSituacao: ativacao.isPending,
    alternarSituacao: async () => {
      if (id === null) return
      const ativa = !(unidade?.ativa ?? true)
      try {
        await ativacao.mutateAsync({ id, ativa })
        toast.success(ativa ? textos.unidades.reativada : textos.unidades.inativada)
      } catch (erro) {
        avisarErro(erro)
      }
    },
    excecoes: (excecoes.data ?? []).map((e) => ({
      data: e.data ?? '',
      dataFormatada: e.data ? formatarData(e.data) : '',
      horario: e.fechado ? textos.unidades.fechada : `${e.abre}–${e.fecha}`,
      motivo: e.motivo ?? '',
    })),
    carregandoExcecoes: excecoes.isPending && id !== null,
    formExcecao,
    salvarExcecao,
    salvandoExcecao: formExcecao.formState.isSubmitting,
    removerExcecao: async (data: string) => {
      if (id === null) return
      try {
        await apagarExcecao.mutateAsync({ unidadeId: id, data })
        toast.success(textos.unidades.excecaoRemovida)
      } catch (erro) {
        avisarErro(erro)
      }
    },
  }
}

export type EdicaoDeUnidadeVM = ReturnType<typeof useEdicaoDeUnidadeVM>
