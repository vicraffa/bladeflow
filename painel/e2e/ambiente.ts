// Ambiente do E2E: portas, banco próprio e usuários de teste (dados fictícios).
import { execFileSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'

export const PORTA_API = 8082
export const PORTA_PAINEL = 5180
export const URL_PAINEL = `http://localhost:${PORTA_PAINEL}`
export const COMPOSE = fileURLToPath(new URL('./compose.e2e.yaml', import.meta.url))

export const SENHA = 'senha-do-e2e-1'

/** Sessões guardadas pelo preparo (pasta ignorada pelo git). */
export const SESSAO = {
  admin: 'e2e/.auth/admin.json',
  atendente: 'e2e/.auth/atendente.json',
  barbeiro: 'e2e/.auth/barbeiro.json',
}

export const usuarios = {
  admin: { nome: 'Admin E2E', telefone: '11900000001', e164: '+5511900000001' },
  atendente: { nome: 'Atendente E2E', telefone: '11900000002', e164: '+5511900000002' },
  barbeiro: { nome: 'Barbeiro Só E2E', telefone: '11900000003', e164: '+5511900000003' },
  cliente: { nome: 'Cliente E2E', telefone: '11900000004', e164: '+5511900000004' },
}

export function sql(comando: string): string {
  return execFileSync(
    'docker',
    [
      'compose',
      '-f',
      COMPOSE,
      'exec',
      '-T',
      'postgres',
      'psql',
      '-U',
      'bladeflow',
      '-d',
      'bladeflow',
      '-v',
      'ON_ERROR_STOP=1',
      '-tAc',
      comando,
    ],
    { encoding: 'utf8' },
  )
}

/**
 * Cria no banco do E2E um usuário com um único perfil, reaproveitando o hash da senha do ADMIN
 * inicial (não há rota de Equipe ainda). Idempotente.
 */
export function criarUsuarioComPerfil(
  u: { nome: string; e164: string },
  perfil: 'ATENDENTE' | 'BARBEIRO' | 'CLIENTE',
) {
  sql(
    `INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, ativo, criado_em)
     SELECT '${u.nome}', '${u.e164}', senha_hash, true, true, now()
       FROM usuario WHERE telefone = '${usuarios.admin.e164}'
     ON CONFLICT DO NOTHING`,
  )
  sql(
    `INSERT INTO usuario_perfil (usuario_id, perfil)
     SELECT id, '${perfil}' FROM usuario WHERE telefone = '${u.e164}'
     ON CONFLICT DO NOTHING`,
  )
}
