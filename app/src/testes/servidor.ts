// Servidor MSW dos testes. As respostas são tipadas com os schemas do cliente gerado
// (frontend.md: mock de rede com os tipos do contrato).
import type { Esquemas } from '@bladeflow/api-client'
import { HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { URL_DA_API } from '@/lib/config'

export const servidor = setupServer()

/** Caminho completo de uma rota da API (`rota('/v1/me')`). */
export function rota(caminho: string): string {
  return `${URL_DA_API}${caminho}`
}

export function problema(status: number, codigo: string, extras: Record<string, unknown> = {}) {
  return HttpResponse.json(
    { type: 'about:blank', status, detail: codigo, codigo, ...extras },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  )
}

export function json<T>(corpo: T, status = 200) {
  return HttpResponse.json(corpo as object, { status })
}

/** Sessão do canal APP com tokens de exemplo (o número diferencia as renovações). */
export function sessao(n = 1): Esquemas['SessaoAppResponse'] {
  return {
    tokenAcesso: `acesso-${n}`,
    acessoExpiraEm: '2026-12-23T15:15:00-03:00',
    tokenRenovacao: `renovacao-${n}`,
    renovacaoExpiraEm: '2027-01-22T15:00:00-03:00',
  }
}

export const exemplos = {
  cliente: {
    id: 7,
    nome: 'Carlos Lima',
    telefone: '+5511987654321',
    perfis: ['CLIENTE'],
  } satisfies Esquemas['MeResponse'],
  termos: { versao: '2026-12' } satisfies Esquemas['TermosResponse'],
  semAgendamentos: {
    itens: [],
    pagina: 0,
    tamanho: 20,
    total: 0,
  } satisfies Esquemas['PaginaAgendamentoResposta'],
}
