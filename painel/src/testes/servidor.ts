// Servidor MSW dos testes. As respostas são tipadas com os schemas do cliente gerado
// (frontend.md: mock de rede com os tipos do contrato).
import type { Esquemas } from '@bladeflow/api-client'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'

export const servidor = setupServer()

export function problema(status: number, codigo: string, extras: Record<string, unknown> = {}) {
  return HttpResponse.json(
    { type: 'about:blank', status, detail: codigo, codigo, ...extras },
    { status, headers: { 'Content-Type': 'application/problem+json' } },
  )
}

export function json<T>(corpo: T, status = 200) {
  return HttpResponse.json(corpo as object, { status })
}

export const exemplos = {
  admin: {
    id: 1,
    nome: 'Ana Paula',
    perfis: ['ADMIN', 'ATENDENTE'],
  } satisfies Esquemas['MeResponse'],
  atendente: { id: 2, nome: 'Bia Souza', perfis: ['ATENDENTE'] } satisfies Esquemas['MeResponse'],
  barbeiro: { id: 3, nome: 'João Lima', perfis: ['BARBEIRO'] } satisfies Esquemas['MeResponse'],
  unidadeCentro: {
    id: 10,
    nome: 'Centro',
    endereco: 'Rua A, 100',
    telefone: '+5511987654321',
    antecedenciaCancelamentoHoras: 24,
    ativa: true,
    funcionamento: [
      { diaSemana: 1, inicio: '09:00', fim: '19:00' },
      { diaSemana: 2, inicio: '09:00', fim: '19:00' },
    ],
  } satisfies Esquemas['UnidadeResposta'],
  unidadeNorte: {
    id: 11,
    nome: 'Norte',
    endereco: 'Rua B, 200',
    telefone: '+5511912345678',
    antecedenciaCancelamentoHoras: 12,
    ativa: true,
    funcionamento: [],
  } satisfies Esquemas['UnidadeResposta'],
  corte: {
    id: 20,
    nome: 'Corte',
    duracaoMinutos: 30,
    precoReferencia: '45.00',
    ativo: true,
  } satisfies Esquemas['ServicoResposta'],
  barba: {
    id: 21,
    nome: 'Barba',
    duracaoMinutos: 15,
    precoReferencia: '25.00',
    ativo: true,
  } satisfies Esquemas['ServicoResposta'],
}

/** Sessão autenticada com um perfil e cadastros vazios. */
export function sessaoCom(me: Esquemas['MeResponse']) {
  servidor.use(
    http.get('/v1/me', () => json(me)),
    http.get('/v1/unidades', () =>
      json<Esquemas['UnidadeResposta'][]>([exemplos.unidadeCentro, exemplos.unidadeNorte]),
    ),
    http.get('/v1/unidades/:id', ({ params }) =>
      json(params.id === '11' ? exemplos.unidadeNorte : exemplos.unidadeCentro),
    ),
  )
}
