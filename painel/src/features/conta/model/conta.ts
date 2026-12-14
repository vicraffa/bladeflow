// Model da Conta (`/conta`, todos os perfis; P40): troca de senha. Os dados vêm do `useMe` da sessão.
import { useMutation } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export function useTrocarSenha() {
  return useMutation({
    mutationFn: (corpo: { senhaAtual: string; novaSenha: string }) =>
      exigir(api.PUT('/v1/me/senha', { body: corpo })),
  })
}
