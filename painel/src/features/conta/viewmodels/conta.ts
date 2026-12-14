// Conta (`/conta`, todos os perfis; P40): dados só leitura, troca de senha e sair. A troca mantém
// esta sessão e encerra as outras; a senha atual errada aparece no próprio campo.
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { z } from 'zod'
import { formatarTelefone } from '@bladeflow/dominio'
import { useMe, useSair, type Me } from '@/features/sessao/model/sessao'
import { ErroDaApi, errosDeCampo, textoDoErro } from '@/lib/erros'
import { useTrocarSenha } from '../model/conta'
import { textos } from '../textos'

const v = textos.validacao
const ORDEM = ['ADMIN', 'ATENDENTE', 'BARBEIRO'] as const

export const schemaDaTroca = z
  .object({
    senhaAtual: z.string().min(1, v.senhaAtual).max(128, v.senhaAtual),
    novaSenha: z.string().min(8, v.novaSenha).max(128, v.novaSenha),
    confirmacao: z.string(),
  })
  .refine((d) => d.novaSenha === d.confirmacao, {
    message: v.senhasDiferentes,
    path: ['confirmacao'],
  })

export type DadosDaTroca = z.infer<typeof schemaDaTroca>

/** Dados para mostrar: telefone formatado e só os perfis da equipe, na ordem do menu. */
export function dadosDaConta(me: Me) {
  const perfis = me.perfis ?? []
  return {
    nome: me.nome ?? '',
    telefone: formatarTelefone(me.telefone ?? ''),
    perfis: ORDEM.filter((p) => perfis.includes(p)).map((p) => textos.perfil[p] ?? p),
  }
}

export function useContaVM() {
  const me = useMe()
  const sair = useSair()
  const navegar = useNavigate()
  return {
    dados: me.data ? dadosDaConta(me.data) : null,
    carregando: me.isPending,
    erro: me.isError,
    tentarDeNovo: () => void me.refetch(),
    saindo: sair.isPending,
    sair: () =>
      sair.mutate(undefined, {
        onSettled: () => navegar('/login', { replace: true }),
      }),
  }
}

export type ContaVM = ReturnType<typeof useContaVM>

export function useTrocaDeSenhaVM() {
  const trocar = useTrocarSenha()
  const [mostrarSenhas, setMostrarSenhas] = useState(false)
  const form = useForm<DadosDaTroca>({
    resolver: zodResolver(schemaDaTroca),
    defaultValues: { senhaAtual: '', novaSenha: '', confirmacao: '' },
  })
  const salvar = form.handleSubmit(async (dados) => {
    try {
      await trocar.mutateAsync({ senhaAtual: dados.senhaAtual, novaSenha: dados.novaSenha })
      toast.success(textos.trocada, { description: textos.trocadaAjuda })
      form.reset()
      setMostrarSenhas(false)
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.codigo === 'SENHA_ATUAL_INCORRETA') {
        form.setError('senhaAtual', { type: 'api', message: textos.senhaAtualIncorreta })
        return
      }
      const porCampo = errosDeCampo(erro)
      let algum = false
      for (const campo of ['senhaAtual', 'novaSenha'] as const) {
        if (porCampo[campo]) {
          form.setError(campo, { type: 'api', message: porCampo[campo] })
          algum = true
        }
      }
      if (!algum) {
        const texto = textoDoErro(erro, textos.erros)
        toast.error(texto.titulo, { description: texto.mensagem })
      }
    }
  })
  return {
    form,
    salvar,
    salvando: form.formState.isSubmitting,
    mostrarSenhas,
    setMostrarSenhas,
  }
}

export type TrocaDeSenhaVM = ReturnType<typeof useTrocaDeSenhaVM>
