import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate } from 'react-router'
import { z } from 'zod'
import { errosDeCampo, textoDoErro } from '@/lib/erros'
import { consultaDoMe } from '@/shared/model/sessao'
import { telaInicial } from '../model/perfis'
import { usePedirCodigo, useRedefinirSenha } from '../model/sessao'
import { errosDaSessao, textos } from '../textos'

const schemaTelefone = z.object({
  telefone: z.string().trim().min(1, textos.validacao.telefone),
})

const schemaCodigo = z
  .object({
    codigo: z
      .string()
      .trim()
      .regex(/^\d{6}$/, textos.validacao.codigo),
    novaSenha: z.string().min(8, textos.validacao.novaSenha).max(128, textos.validacao.novaSenha),
    confirmacao: z.string(),
  })
  .refine((d) => d.novaSenha === d.confirmacao, {
    message: textos.validacao.senhasDiferentes,
    path: ['confirmacao'],
  })

export type DadosDoTelefone = z.infer<typeof schemaTelefone>
export type DadosDoCodigo = z.infer<typeof schemaCodigo>

function juntar(texto: { titulo: string; mensagem?: string }) {
  return texto.mensagem ? `${texto.titulo} ${texto.mensagem}` : texto.titulo
}

export function useRecuperacaoDeSenhaVM() {
  const navegar = useNavigate()
  const cliente = useQueryClient()
  const pedir = usePedirCodigo()
  const redefinir = useRedefinirSenha()
  const [passo, setPasso] = useState<'telefone' | 'codigo'>('telefone')
  const [telefone, setTelefone] = useState('')
  const [erroGeral, setErroGeral] = useState<string | null>(null)

  const formTelefone = useForm<DadosDoTelefone>({
    resolver: zodResolver(schemaTelefone),
    defaultValues: { telefone: '' },
  })
  const formCodigo = useForm<DadosDoCodigo>({
    resolver: zodResolver(schemaCodigo),
    defaultValues: { codigo: '', novaSenha: '', confirmacao: '' },
  })

  const pedirCodigo = formTelefone.handleSubmit(async ({ telefone: numero }) => {
    setErroGeral(null)
    try {
      await pedir.mutateAsync(numero)
      setTelefone(numero)
      setPasso('codigo')
    } catch (erro) {
      const campos = errosDeCampo(erro)
      if (campos.telefone) formTelefone.setError('telefone', { message: campos.telefone })
      else setErroGeral(juntar(textoDoErro(erro, errosDaSessao)))
    }
  })

  const salvar = formCodigo.handleSubmit(async ({ codigo, novaSenha }) => {
    setErroGeral(null)
    try {
      await redefinir.mutateAsync({ telefone, codigo, novaSenha })
      const me = await cliente.fetchQuery(consultaDoMe)
      navegar(telaInicial(me.perfis ?? []), { replace: true })
    } catch (erro) {
      const campos = errosDeCampo(erro)
      if (campos.codigo) formCodigo.setError('codigo', { message: campos.codigo })
      else if (campos.novaSenha) formCodigo.setError('novaSenha', { message: campos.novaSenha })
      else setErroGeral(juntar(textoDoErro(erro, errosDaSessao)))
    }
  })

  return {
    passo,
    telefone,
    formTelefone,
    formCodigo,
    pedirCodigo,
    salvar,
    enviando: formTelefone.formState.isSubmitting || formCodigo.formState.isSubmitting,
    erroGeral,
    usarOutroNumero: () => {
      setErroGeral(null)
      formCodigo.reset()
      setPasso('telefone')
    },
  }
}

export type RecuperacaoDeSenhaVM = ReturnType<typeof useRecuperacaoDeSenhaVM>
