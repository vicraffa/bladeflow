import type { Esquemas } from '@bladeflow/api-client'
import { ErroDaApi } from '@bladeflow/api-client'
import { zodResolver } from '@hookform/resolvers/zod'
import { useRouter } from 'expo-router'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { useConfirmarCadastro, useCriarConta, useTermos } from '../model/conta'
import { textos } from '../textos'
import { aplicarErrosDeCampo, mensagemDoErro } from './mensagem'

const v = textos.validacao

const schemaDados = z
  .object({
    nome: z.string().trim().min(1, v.nome).max(120, v.nomeLongo),
    telefone: z.string().trim().min(1, v.telefone),
    senha: z.string().min(8, v.novaSenha).max(128, v.novaSenha),
    confirmacao: z.string(),
    aceite: z.boolean().refine((marcado) => marcado, v.termos),
  })
  .refine((d) => d.senha === d.confirmacao, { message: v.senhasDiferentes, path: ['confirmacao'] })

const schemaCodigo = z.object({
  codigo: z
    .string()
    .trim()
    .regex(/^\d{6}$/, v.codigo),
})

export type DadosDoCadastro = z.infer<typeof schemaDados>
export type DadosDoCodigo = z.infer<typeof schemaCodigo>

export function useCadastroVM() {
  const roteador = useRouter()
  const termos = useTermos()
  const criar = useCriarConta()
  const confirmar = useConfirmarCadastro()
  const [passo, setPasso] = useState<'dados' | 'codigo'>('dados')
  const [enviado, setEnviado] = useState<Esquemas['CadastroRequest'] | null>(null)
  const [erroGeral, setErroGeral] = useState<string | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)

  const formDados = useForm<DadosDoCadastro>({
    resolver: zodResolver(schemaDados),
    defaultValues: { nome: '', telefone: '', senha: '', confirmacao: '', aceite: false },
  })
  const formCodigo = useForm<DadosDoCodigo>({
    resolver: zodResolver(schemaCodigo),
    defaultValues: { codigo: '' },
  })

  const versaoTermos = termos.data?.versao ?? null

  const continuar = formDados.handleSubmit(async ({ nome, telefone, senha }) => {
    setErroGeral(null)
    if (!versaoTermos) {
      setErroGeral(textos.cadastro.termosIndisponiveis)
      return
    }
    const pedido = { nome, telefone, senha, versaoTermos }
    try {
      await criar.mutateAsync(pedido)
      setEnviado(pedido)
      setAviso(null)
      formCodigo.reset()
      setPasso('codigo')
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.codigo === 'TERMOS_DESATUALIZADOS') {
        formDados.setValue('aceite', false)
        await termos.refetch()
      }
      if (!aplicarErrosDeCampo(erro, formDados, ['nome', 'telefone', 'senha'])) {
        setErroGeral(mensagemDoErro(erro))
      }
    }
  })

  const confirmarCodigo = formCodigo.handleSubmit(async ({ codigo }) => {
    if (!enviado) return
    setErroGeral(null)
    setAviso(null)
    try {
      // Com a sessão iniciada, o layout raiz troca para a área do cliente.
      await confirmar.mutateAsync({ telefone: enviado.telefone, codigo })
    } catch (erro) {
      if (!aplicarErrosDeCampo(erro, formCodigo, ['codigo'])) setErroGeral(mensagemDoErro(erro))
    }
  })

  const reenviar = async () => {
    if (!enviado) return
    setErroGeral(null)
    setAviso(null)
    try {
      await criar.mutateAsync(enviado)
      setAviso(textos.codigo.reenviado)
    } catch (erro) {
      setErroGeral(mensagemDoErro(erro))
    }
  }

  return {
    passo,
    telefone: enviado?.telefone ?? '',
    versaoTermos,
    termosCarregando: termos.isPending,
    formDados,
    formCodigo,
    continuar: () => void continuar(),
    confirmarCodigo: () => void confirmarCodigo(),
    reenviar: () => void reenviar(),
    enviando: formDados.formState.isSubmitting,
    confirmando: formCodigo.formState.isSubmitting,
    reenviando: criar.isPending && passo === 'codigo',
    erroGeral,
    aviso,
    usarOutroNumero: () => {
      setErroGeral(null)
      setAviso(null)
      setPasso('dados')
    },
    irParaEntrada: () => roteador.back(),
  }
}

export type CadastroVM = ReturnType<typeof useCadastroVM>
