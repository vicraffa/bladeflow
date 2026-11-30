// Perfis do painel e tela inicial (painel-v1.md). A interface só esconde; quem protege é a API.
import { textos } from '../textos'

export type Perfil = 'ADMIN' | 'ATENDENTE' | 'BARBEIRO'

export function temAlgum(perfis: readonly string[], aceitos: readonly Perfil[]): boolean {
  return aceitos.some((perfil) => perfis.includes(perfil))
}

/** `/agenda` para ADMIN e ATENDENTE; `/minha-agenda` para quem é só BARBEIRO. */
export function telaInicial(perfis: readonly string[]): string {
  if (temAlgum(perfis, ['ADMIN', 'ATENDENTE'])) return '/agenda'
  if (perfis.includes('BARBEIRO')) return '/minha-agenda'
  return '/conta'
}

/** "Admin · Atendente": rótulo neutro em gênero para o rodapé do menu. */
export function rotuloDosPerfis(perfis: readonly string[]): string {
  return (['ADMIN', 'ATENDENTE', 'BARBEIRO'] as const)
    .filter((perfil) => perfis.includes(perfil))
    .map((perfil) => textos.perfis[perfil])
    .join(' · ')
}
