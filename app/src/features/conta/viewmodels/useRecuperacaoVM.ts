import { zodResolver } from '@hookform/resolvers/zod'
import { useRouter } from 'expo-router'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { usePedirCodigoDeRecuperacao, useRedefinirSenha } from '../model/conta'
import { textos } from '../textos'
import { aplicarErrosDeCampo, mensagemDoErro } from './mensagem'

const v = textos.validacao

const schemaTelefone = z.object({
  telefone: z.string().trim().min(1, v.telefone),
})

const schemaCodigo = z
  .object({
    codigo: z
      .string()
      .trim()
      .regex(/^\d{6}$/, v.codigo),
    novaSenha: z.string().min(8, v.novaSenha).max(128, v.novaSenha),
    confirmacao: z.string(),
  })
  .refine((d) => d.novaSenha === d.confirmacao, {
    message: v.senhasDiferentes,
    path: ['confirmacao'],
  })

export type DadosDoTelefone = z.infer<typeof schemaTelefone>
export type DadosDaRedefinicao = z.infer<typeof schemaCodigo>

export function useRecuperacaoVM() {
  const roteador = useRouter()
  const pedir = usePedirCodigoDeRecuperacao()
  const redefinir = useRedefinirSenha()
  const [passo, setPasso] = useState<'telefone' | 'codigo'>('telefone')
  const [telefone, setTelefone] = useState('')
  const [erroGeral, setErroGeral] = useState<string | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)

  const formTelefone = useForm<DadosDoTelefone>({
    resolver: zodResolver(schemaTelefone),
    defaultValues: { telefone: '' },
  })
  const formCodigo = useForm<DadosDaRedefinicao>({
    resolver: zodResolver(schemaCodigo),
    defaultValues: { codigo: '', novaSenha: '', confirmacao: '' },
  })

  const pedirCodigo = formTelefone.handleSubmit(async ({ telefone: numero }) => {
    setErroGeral(null)
    try {
      await pedir.mutateAsync(numero)
      setTelefone(numero)
      setAviso(null)
      formCodigo.reset()
      setPasso('codigo')
    } catch (erro) {
      if (!aplicarErrosDeCampo(erro, formTelefone, ['telefone'])) {
        setErroGeral(mensagemDoErro(erro))
      }
    }
  })

  const salvar = formCodigo.handleSubmit(async ({ codigo, novaSenha }) => {
    setErroGeral(null)
    setAviso(null)
    try {
      // Com a sessão iniciada, o layout raiz troca para a área do cliente.
      await redefinir.mutateAsync({ telefone, codigo, novaSenha })
    } catch (erro) {
      if (!aplicarErrosDeCampo(erro, formCodigo, ['codigo', 'novaSenha'])) {
        setErroGeral(mensagemDoErro(erro))
      }
    }
  })

  const reenviar = async () => {
    setErroGeral(null)
    setAviso(null)
    try {
      await pedir.mutateAsync(telefone)
      setAviso(textos.codigo.reenviado)
    } catch (erro) {
      setErroGeral(mensagemDoErro(erro))
    }
  }

  return {
    passo,
    telefone,
    formTelefone,
    formCodigo,
    pedirCodigo: () => void pedirCodigo(),
    salvar: () => void salvar(),
    reenviar: () => void reenviar(),
    enviando: formTelefone.formState.isSubmitting,
    salvando: formCodigo.formState.isSubmitting,
    reenviando: pedir.isPending && passo === 'codigo',
    erroGeral,
    aviso,
    usarOutroNumero: () => {
      setErroGeral(null)
      setAviso(null)
      setPasso('telefone')
    },
    voltar: () => roteador.back(),
  }
}

export type RecuperacaoVM = ReturnType<typeof useRecuperacaoVM>
