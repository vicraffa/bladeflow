import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { json, servidor } from '@/testes/servidor'
import type { UsuarioDaEquipe } from '../model/equipe'
import { schemaDoNovoUsuario, useEdicaoDeUsuarioVM, useEquipeVM, useNovoUsuarioVM } from './equipe'

const eu: UsuarioDaEquipe = {
  id: 1,
  nome: 'Dono',
  telefone: '+5511987654321',
  perfis: ['ADMIN', 'BARBEIRO', 'CLIENTE'],
  situacao: 'ATIVO',
  voce: true,
}
const atendente: UsuarioDaEquipe = {
  id: 2,
  nome: 'Atendente',
  telefone: '+5511912345678',
  perfis: ['ATENDENTE'],
  situacao: 'AGUARDANDO_PRIMEIRO_ACESSO',
  voce: false,
}
const desativado: UsuarioDaEquipe = { ...atendente, id: 3, nome: 'Saiu', situacao: 'DESATIVADO' }

const embrulho = criarEmbrulho('/equipe')

describe('schemaDoNovoUsuario', () => {
  it('nome, telefone com DDD e ao menos um perfil', () => {
    const valido = {
      nome: 'Ana',
      telefone: '(11) 98765-4321',
      perfis: { ADMIN: false, ATENDENTE: true },
    }
    expect(schemaDoNovoUsuario.safeParse(valido).success).toBe(true)
    const erros = (dados: object) =>
      schemaDoNovoUsuario.safeParse({ ...valido, ...dados }).error?.issues.map((i) => i.message)
    expect(erros({ nome: ' ' })).toEqual(['Informe o nome (até 120 caracteres).'])
    expect(erros({ telefone: '1234' })).toEqual([
      'Informe um telefone com DDD, ex.: (11) 98765-4321.',
    ])
    expect(erros({ perfis: { ADMIN: false, ATENDENTE: false } })).toEqual([
      'Marque ao menos um perfil.',
    ])
  })
})

describe('useEquipeVM', () => {
  it('esconde desativados até marcar o filtro; perfis sem Cliente, telefone formatado', async () => {
    servidor.use(http.get('/v1/usuarios', () => json([eu, atendente, desativado])))
    const { result } = renderHook(() => useEquipeVM(), { wrapper: embrulho })
    await waitFor(() => expect(result.current.linhas).toHaveLength(2))
    expect(result.current.linhas[0]).toEqual({
      id: 1,
      nome: 'Dono',
      voce: true,
      telefone: '(11) 98765-4321',
      perfis: ['Admin', 'Barbeiro'],
      situacao: 'ATIVO',
    })
    act(() => result.current.setMostrarDesativados(true))
    expect(result.current.linhas.map((l) => l.nome)).toEqual(['Dono', 'Atendente', 'Saiu'])
    act(() => result.current.abrirEdicao(2))
    expect(result.current.usuarioEmEdicao?.nome).toBe('Atendente')
  })
})

describe('useNovoUsuarioVM', () => {
  it('cria com os perfis marcados e fecha', async () => {
    const corpos: unknown[] = []
    servidor.use(
      http.post('/v1/usuarios', async ({ request }) => {
        corpos.push(await request.json())
        return json(atendente, 201)
      }),
    )
    let fechou = false
    const { result } = renderHook(() => useNovoUsuarioVM(() => (fechou = true)), {
      wrapper: embrulho,
    })
    act(() => {
      result.current.form.setValue('nome', ' Ana ')
      result.current.form.setValue('telefone', '(11) 98765-4321')
      result.current.form.setValue('perfis.ADMIN', true)
    })
    await act(() => result.current.salvar())
    expect(corpos).toEqual([
      { nome: 'Ana', telefone: '(11) 98765-4321', perfis: ['ADMIN', 'ATENDENTE'] },
    ])
    expect(fechou).toBe(true)
  })
})

describe('useEdicaoDeUsuarioVM', () => {
  it('a própria conta não tira o Admin nem se desativa; barbeiro pode ficar sem marcar', () => {
    const { result } = renderHook(() => useEdicaoDeUsuarioVM(eu, () => undefined), {
      wrapper: embrulho,
    })
    expect(result.current.adminTravado).toBe(true)
    expect(result.current.podeDesativar).toBe(false)
    expect(result.current.barbeiro).toBe(true)
  })

  it('envia os perfis; desativar pede confirmação', async () => {
    const chamadas: unknown[] = []
    servidor.use(
      http.put('/v1/usuarios/2/perfis', async ({ request }) => {
        chamadas.push(await request.json())
        return json(atendente)
      }),
      http.post('/v1/usuarios/2/desativacao', () => {
        chamadas.push('desativar')
        return json({ ...atendente, situacao: 'DESATIVADO' })
      }),
    )
    const { result } = renderHook(() => useEdicaoDeUsuarioVM(atendente, () => undefined), {
      wrapper: embrulho,
    })
    expect(result.current.aguardando).toBe(true)
    act(() => result.current.form.setValue('perfis.ADMIN', true))
    await act(() => result.current.salvar())
    expect(chamadas).toEqual([{ perfis: ['ADMIN', 'ATENDENTE'] }])

    await act(() => result.current.alternarSituacao())
    expect(result.current.confirmaDesativacao).toBe(true)
    await act(() => result.current.alternarSituacao())
    expect(chamadas).toEqual([{ perfis: ['ADMIN', 'ATENDENTE'] }, 'desativar'])
  })

  it('sem perfil marcado não envia', async () => {
    let chamou = false
    servidor.use(
      http.put('/v1/usuarios/2/perfis', () => {
        chamou = true
        return json(atendente)
      }),
    )
    const { result } = renderHook(() => useEdicaoDeUsuarioVM(atendente, () => undefined), {
      wrapper: embrulho,
    })
    act(() => result.current.form.setValue('perfis.ATENDENTE', false))
    await act(() => result.current.salvar())
    expect(chamou).toBe(false)
    expect(
      result.current.form.formState.errors.perfis?.root?.message ??
        result.current.form.formState.errors.perfis?.message,
    ).toBe('Marque ao menos um perfil.')
  })
})
