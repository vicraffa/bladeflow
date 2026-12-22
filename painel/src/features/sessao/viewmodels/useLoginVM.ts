import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { useLocation, useNavigate } from 'react-router'
import { z } from 'zod'
import { textoDoErro } from '@/lib/erros'
import { consultaDoMe } from '@/shared/model/sessao'
import { telaInicial } from '../model/perfis'
import { useEntrar } from '../model/sessao'
import { errosDaSessao, textos } from '../textos'

const schema = z.object({
  telefone: z.string().trim().min(1, textos.validacao.telefone),
  senha: z.string().min(1, textos.validacao.senha),
})

export type DadosDoLogin = z.infer<typeof schema>

export function useLoginVM() {
  const navegar = useNavigate()
  const local = useLocation()
  const cliente = useQueryClient()
  const entrar = useEntrar()
  const [erroGeral, setErroGeral] = useState<string | null>(null)
  const form = useForm<DadosDoLogin>({
    resolver: zodResolver(schema),
    defaultValues: { telefone: '', senha: '' },
  })
  const estado = local.state as { de?: string; sessaoEncerrada?: boolean } | null

  const enviar = form.handleSubmit(async (dados) => {
    setErroGeral(null)
    try {
      await entrar.mutateAsync(dados)
      await cliente.invalidateQueries({ queryKey: consultaDoMe.queryKey })
      const me = await cliente.fetchQuery(consultaDoMe)
      navegar(estado?.de ?? telaInicial(me.perfis ?? []), { replace: true })
    } catch (erro) {
      const texto = textoDoErro(erro, errosDaSessao)
      setErroGeral(texto.mensagem ? `${texto.titulo} ${texto.mensagem}` : texto.titulo)
    }
  })

  return {
    form,
    enviar,
    enviando: form.formState.isSubmitting,
    erroGeral,
    sessaoEncerrada: estado?.sessaoEncerrada === true,
  }
}

export type LoginVM = ReturnType<typeof useLoginVM>
