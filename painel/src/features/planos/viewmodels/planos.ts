// Planos (`/planos`, só ADMIN): lista com inativos e painel de criar/editar, com a validação da API
// (SPEC 4.4, P37). Serviços do plano: os ativos, mais os inativos que o plano já tem (para
// desmarcar).
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { emCentavos, formatarDinheiro, paraTextoDeValor, paraValorDaApi } from '@bladeflow/dominio'
import { errosDeCampo, textoDoErro } from '@/lib/erros'
import {
  useAtivacaoDoPlano,
  useCriarPlano,
  useEditarPlano,
  usePlanosDaGestao,
  type DadosDoPlano,
  type Plano,
} from '../model/planos'
import { textos } from '../textos'

const v = textos.validacao

const inteiroEntre = (min: number, max: number) => (s: string) =>
  /^\d+$/.test(s.trim()) && Number(s) >= min && Number(s) <= max

const schemaDoItem = z
  .object({
    servicoId: z.number(),
    nome: z.string(),
    inativo: z.boolean(),
    incluido: z.boolean(),
    ilimitado: z.boolean(),
    quantidade: z.string(),
  })
  .superRefine((item, ctx) => {
    if (item.incluido && !item.ilimitado && !inteiroEntre(1, 100)(item.quantidade))
      ctx.addIssue({ code: 'custom', path: ['quantidade'], message: v.quantidade })
    if (item.incluido && item.inativo)
      ctx.addIssue({ code: 'custom', path: ['incluido'], message: textos.servicoInativo })
  })

export const schemaDoPlano = z.object({
  nome: z.string().trim().min(1, v.nome).max(80, v.nome),
  preco: z.string().refine((p) => {
    const valor = paraValorDaApi(p)
    return valor != null && emCentavos(valor) > 0
  }, v.preco),
  duracaoMeses: z.string().refine(inteiroEntre(1, 24), v.duracao),
  maxAgendamentosFuturos: z.string().refine(inteiroEntre(1, 100), v.maxFuturos),
  itens: z.array(schemaDoItem).refine((itens) => itens.some((i) => i.incluido), v.itens),
})

export type DadosDoFormularioDePlano = z.infer<typeof schemaDoPlano>

/** Corpo do PUT/POST: só os serviços marcados; ilimitado vai como quantidade nula. */
export function paraEnvio(dados: DadosDoFormularioDePlano): DadosDoPlano {
  return {
    nome: dados.nome.trim(),
    preco: paraValorDaApi(dados.preco) ?? dados.preco,
    duracaoMeses: Number(dados.duracaoMeses),
    maxAgendamentosFuturos: Number(dados.maxAgendamentosFuturos),
    itens: dados.itens
      .filter((i) => i.incluido)
      .map((i) => ({
        servicoId: i.servicoId,
        quantidadePorCiclo: i.ilimitado ? null : Number(i.quantidade),
      })) as DadosDoPlano['itens'],
  }
}

export function resumoDosItens(p: Plano) {
  return (p.itens ?? []).map((i) => textos.item(i.nome ?? '', i.quantidadePorCiclo)).join(' · ')
}

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textos.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

export function usePlanosVM() {
  const [mostrarInativos, setMostrarInativos] = useState(false)
  const consulta = usePlanosDaGestao(mostrarInativos)
  const [painel, setPainel] = useState<{ aberto: boolean; id: number | null }>({
    aberto: false,
    id: null,
  })
  return {
    linhas: (consulta.data ?? []).map((p) => ({
      id: p.id ?? 0,
      nome: p.nome ?? '',
      preco: formatarDinheiro(p.preco ?? '0.00'),
      duracao: textos.meses(p.duracaoMeses ?? 1),
      servicos: resumoDosItens(p),
      maxFuturos: String(p.maxAgendamentosFuturos ?? 0),
      ativo: p.ativo ?? true,
    })),
    carregando: consulta.isPending,
    erro: consulta.isError,
    mostrarInativos,
    setMostrarInativos,
    painelAberto: painel.aberto,
    planoEmEdicao: consulta.data?.find((p) => p.id === painel.id) ?? null,
    abrirNovo: () => setPainel({ aberto: true, id: null }),
    abrirEdicao: (id: number) => setPainel({ aberto: true, id }),
    fechar: () => setPainel((p) => ({ ...p, aberto: false })),
  }
}

export type PlanosVM = ReturnType<typeof usePlanosVM>

/** Monta com os serviços já carregados (a página passa `key` para recomeçar). */
export function useEdicaoDePlanoVM(
  plano: Plano | null,
  servicos: { id: number; nome: string; ativo: boolean }[],
  aoFechar: () => void,
) {
  const id = plano?.id ?? null
  const criar = useCriarPlano()
  const editar = useEditarPlano()
  const ativacao = useAtivacaoDoPlano()
  const [confirmaInativacao, setConfirmaInativacao] = useState(false)
  const doPlano = new Map((plano?.itens ?? []).map((i) => [i.servicoId, i.quantidadePorCiclo]))
  const visiveis = servicos.filter((s) => s.ativo || doPlano.has(s.id))

  const form = useForm<DadosDoFormularioDePlano>({
    resolver: zodResolver(schemaDoPlano),
    defaultValues: {
      nome: plano?.nome ?? '',
      preco: plano?.preco ? paraTextoDeValor(plano.preco) : '',
      duracaoMeses: String(plano?.duracaoMeses ?? 1),
      maxAgendamentosFuturos: String(plano?.maxAgendamentosFuturos ?? 2),
      itens: visiveis.map((s) => {
        const quantidade = doPlano.get(s.id)
        return {
          servicoId: s.id,
          nome: s.nome,
          inativo: !s.ativo,
          incluido: doPlano.has(s.id),
          ilimitado: doPlano.has(s.id) && quantidade == null,
          quantidade: quantidade != null ? String(quantidade) : '',
        }
      }),
    },
  })

  const salvar = form.handleSubmit(async (dados) => {
    const corpo = paraEnvio(dados)
    try {
      if (id === null) await criar.mutateAsync(corpo)
      else await editar.mutateAsync({ id, dados: corpo })
      toast.success(textos.salvo)
      aoFechar()
    } catch (erro) {
      const porCampo = errosDeCampo(erro)
      let algum = false
      for (const campo of ['nome', 'preco', 'duracaoMeses', 'maxAgendamentosFuturos'] as const) {
        if (porCampo[campo]) {
          form.setError(campo, { type: 'api', message: porCampo[campo] })
          algum = true
        }
      }
      const doItem = porCampo.itens ?? porCampo.quantidadePorCiclo
      if (doItem) {
        form.setError('itens', { type: 'api', message: doItem })
        algum = true
      }
      if (!algum) avisar(erro)
    }
  })

  const ativo = plano?.ativo ?? true
  return {
    novo: id === null,
    form,
    semServicos: visiveis.length === 0,
    salvar,
    salvando: form.formState.isSubmitting,
    ativo,
    confirmaInativacao,
    alternandoSituacao: ativacao.isPending,
    // Inativar pede um segundo clique; reativar é direto.
    alternarSituacao: async () => {
      if (id === null) return
      if (ativo && !confirmaInativacao) {
        setConfirmaInativacao(true)
        return
      }
      try {
        await ativacao.mutateAsync({ id, ativo: !ativo })
        toast.success(ativo ? textos.inativado : textos.reativado)
        setConfirmaInativacao(false)
      } catch (erro) {
        avisar(erro)
      }
    },
  }
}

export type EdicaoDePlanoVM = ReturnType<typeof useEdicaoDePlanoVM>
