import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { formatarDinheiro, paraTextoDeValor, paraValorDaApi } from '@bladeflow/dominio'
import { useServicos, type Servico } from '@/shared/model/catalogo'
import { useAtivacaoDoServico, useCriarServico, useEditarServico } from '../model/cadastros'
import { textos } from '../textos'
import { avisarErro, mostrarErroNoFormulario } from './comum'

const v = textos.validacao

/** Durações de 15 em 15 minutos, até 8 horas (regra da API). */
export const DURACOES = Array.from({ length: 32 }, (_, i) => (i + 1) * 15)

export const schemaDoServico = z.object({
  nome: z.string().trim().min(1, v.obrigatorio).max(80, v.ate(80)),
  duracaoMinutos: z.string().refine((d) => DURACOES.includes(Number(d)), v.duracao),
  precoReferencia: z.string().refine((p) => paraValorDaApi(p) !== null, v.preco),
})

export type DadosDoFormularioDeServico = z.infer<typeof schemaDoServico>

export function useServicosVM() {
  const [mostrarInativos, setMostrarInativos] = useState(false)
  const consulta = useServicos(mostrarInativos)
  const [painel, setPainel] = useState<{ aberto: boolean; id: number | null }>({
    aberto: false,
    id: null,
  })
  return {
    linhas: (consulta.data ?? []).map((s) => ({
      id: s.id ?? 0,
      nome: s.nome ?? '',
      duracao: textos.servicos.minutos(s.duracaoMinutos ?? 0),
      preco: s.precoReferencia ? formatarDinheiro(s.precoReferencia) : '',
      ativo: s.ativo ?? true,
    })),
    carregando: consulta.isPending,
    erro: consulta.isError,
    mostrarInativos,
    setMostrarInativos,
    painelAberto: painel.aberto,
    servicoEmEdicao: consulta.data?.find((s) => s.id === painel.id) ?? null,
    abrirNovo: () => setPainel({ aberto: true, id: null }),
    abrirEdicao: (id: number) => setPainel({ aberto: true, id }),
    fechar: () => setPainel((p) => ({ ...p, aberto: false })),
  }
}

export type ServicosVM = ReturnType<typeof useServicosVM>

export function useEdicaoDeServicoVM(servico: Servico | null, aoFechar: () => void) {
  const id = servico?.id ?? null
  const criar = useCriarServico()
  const editar = useEditarServico()
  const ativacao = useAtivacaoDoServico()
  const form = useForm<DadosDoFormularioDeServico>({
    resolver: zodResolver(schemaDoServico),
    defaultValues: {
      nome: servico?.nome ?? '',
      duracaoMinutos: String(servico?.duracaoMinutos ?? 30),
      precoReferencia: servico?.precoReferencia ? paraTextoDeValor(servico.precoReferencia) : '',
    },
  })

  const salvar = form.handleSubmit(async (dados) => {
    const corpo = {
      nome: dados.nome,
      duracaoMinutos: Number(dados.duracaoMinutos),
      precoReferencia: paraValorDaApi(dados.precoReferencia) ?? dados.precoReferencia,
    }
    try {
      if (id === null) await criar.mutateAsync(corpo)
      else await editar.mutateAsync({ id, dados: corpo })
      toast.success(textos.servicos.salvo)
      aoFechar()
    } catch (erro) {
      mostrarErroNoFormulario(form, erro, ['nome', 'duracaoMinutos', 'precoReferencia'])
    }
  })

  return {
    novo: id === null,
    form,
    duracoes: DURACOES.map((m) => ({ valor: String(m), rotulo: textos.servicos.minutos(m) })),
    salvar,
    salvando: form.formState.isSubmitting,
    ativo: servico?.ativo ?? true,
    alternandoSituacao: ativacao.isPending,
    alternarSituacao: async () => {
      if (id === null) return
      const ativo = !(servico?.ativo ?? true)
      try {
        await ativacao.mutateAsync({ id, ativo })
        toast.success(ativo ? textos.servicos.reativado : textos.servicos.inativado)
      } catch (erro) {
        avisarErro(erro)
      }
    },
  }
}

export type EdicaoDeServicoVM = ReturnType<typeof useEdicaoDeServicoVM>
