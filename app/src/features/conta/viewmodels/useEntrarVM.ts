import { zodResolver } from '@hookform/resolvers/zod'
import { useRouter } from 'expo-router'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { z } from 'zod'
import { useEntrar } from '../model/conta'
import { textos } from '../textos'
import { aplicarErrosDeCampo, mensagemDoErro } from './mensagem'

const schema = z.object({
  telefone: z.string().trim().min(1, textos.validacao.telefone),
  senha: z.string().min(1, textos.validacao.senha),
})

export type DadosDaEntrada = z.infer<typeof schema>

export function useEntrarVM() {
  const roteador = useRouter()
  const entrar = useEntrar()
  const [erroGeral, setErroGeral] = useState<string | null>(null)
  const form = useForm<DadosDaEntrada>({
    resolver: zodResolver(schema),
    defaultValues: { telefone: '', senha: '' },
  })

  // Com a sessão iniciada, o layout raiz troca para a área do cliente.
  const enviar = form.handleSubmit(async (dados) => {
    setErroGeral(null)
    try {
      await entrar.mutateAsync(dados)
    } catch (erro) {
      if (!aplicarErrosDeCampo(erro, form, ['telefone', 'senha'])) {
        setErroGeral(mensagemDoErro(erro))
      }
    }
  })

  return {
    form,
    enviar: () => void enviar(),
    enviando: form.formState.isSubmitting,
    erroGeral,
    irParaCadastro: () => roteador.push('/cadastro'),
    irParaRecuperacao: () => roteador.push('/recuperacao'),
  }
}

export type EntrarVM = ReturnType<typeof useEntrarVM>
