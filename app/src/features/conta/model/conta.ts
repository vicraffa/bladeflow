// Model da conta do cliente: entrar, criar conta, recuperar a senha, a conta de quem está logado
// e sair. Os tokens que voltam no corpo (canal APP) vão para a sessão (lib/sessao).
import type { Esquemas } from '@bladeflow/api-client'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'
import { encerrarSessao, iniciarSessao } from '@/lib/sessao'

export type Me = Esquemas['MeResponse']

export const contaKeys = {
  me: ['conta', 'me'] as const,
  termos: ['conta', 'termos'] as const,
}

export function useMe() {
  return useQuery({
    queryKey: contaKeys.me,
    queryFn: () => exigir(api.GET('/v1/me')),
    staleTime: 5 * 60_000,
  })
}

export function useTermos() {
  return useQuery({
    queryKey: contaKeys.termos,
    queryFn: () => exigir(api.GET('/v1/config/termos')),
  })
}

export function useEntrar() {
  return useMutation({
    mutationFn: async (dados: { telefone: string; senha: string }) =>
      iniciarSessao(await exigir(api.POST('/v1/auth/login', { body: { ...dados, canal: 'APP' } }))),
  })
}

export function useCriarConta() {
  return useMutation({
    mutationFn: (dados: Esquemas['CadastroRequest']) =>
      exigir(api.POST('/v1/auth/cadastro', { body: dados })),
  })
}

export function useConfirmarCadastro() {
  return useMutation({
    mutationFn: async (dados: Esquemas['ConfirmacaoRequest']) =>
      iniciarSessao(await exigir(api.POST('/v1/auth/cadastro/confirmacao', { body: dados }))),
  })
}

export function usePedirCodigoDeRecuperacao() {
  return useMutation({
    mutationFn: (telefone: string) =>
      exigir(api.POST('/v1/auth/recuperacao', { body: { telefone } })),
  })
}

export function useRedefinirSenha() {
  return useMutation({
    mutationFn: async (dados: { telefone: string; codigo: string; novaSenha: string }) =>
      iniciarSessao(
        await exigir(
          api.POST('/v1/auth/recuperacao/confirmacao', { body: { ...dados, canal: 'APP' } }),
        ),
      ),
  })
}

export function useSair() {
  const cliente = useQueryClient()
  return useMutation({
    // A sessão local termina mesmo se a API não responder: o token de renovação some do aparelho.
    mutationFn: async () => {
      try {
        await api.POST('/v1/auth/logout')
      } finally {
        await encerrarSessao()
      }
    },
    onSettled: () => cliente.clear(),
  })
}
