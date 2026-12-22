// Model da tela de login: entrar e recuperar a senha. A sessão de quem está logado fica em @/shared/model/sessao.
import { useMutation } from '@tanstack/react-query'
import { api, exigir } from '@/lib/api'

export function useEntrar() {
  return useMutation({
    mutationFn: (dados: { telefone: string; senha: string }) =>
      exigir(api.POST('/v1/auth/login', { body: { ...dados, canal: 'PAINEL' } })),
  })
}

export function usePedirCodigo() {
  return useMutation({
    mutationFn: (telefone: string) =>
      exigir(api.POST('/v1/auth/recuperacao', { body: { telefone } })),
  })
}

export function useRedefinirSenha() {
  return useMutation({
    mutationFn: (dados: { telefone: string; codigo: string; novaSenha: string }) =>
      exigir(api.POST('/v1/auth/recuperacao/confirmacao', { body: { ...dados, canal: 'PAINEL' } })),
  })
}
