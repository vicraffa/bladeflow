// Equipe (`/equipe`, só ADMIN; P27, ADR-0030): lista com filtro de desativados e painel de criar
// ou editar. A Equipe marca Admin e Atendente; Barbeiro aparece, mas muda na aba Barbeiros.
import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { formatarTelefone } from '@bladeflow/dominio'
import { errosDeCampo, textoDoErro } from '@/lib/erros'
import {
  useAtivacaoDoUsuario,
  useCriarUsuario,
  useEquipe,
  useMudarPerfis,
  type PerfilMarcavel,
  type UsuarioDaEquipe,
} from '../model/equipe'
import { textos } from '../textos'

const v = textos.validacao
const MARCAVEIS: PerfilMarcavel[] = ['ADMIN', 'ATENDENTE']
const ORDEM = ['ADMIN', 'ATENDENTE', 'BARBEIRO'] as const

const perfisMarcados = z
  .object({ ADMIN: z.boolean(), ATENDENTE: z.boolean() })
  .refine((p) => p.ADMIN || p.ATENDENTE, v.perfis)

export const schemaDoNovoUsuario = z.object({
  nome: z.string().trim().min(1, v.nome).max(120, v.nome),
  telefone: z
    .string()
    .trim()
    .refine((tel) => /^\+?\d{10,13}$/.test(tel.replace(/[\s()-]/g, '')), v.telefone),
  perfis: perfisMarcados,
})

export type DadosDoNovoUsuario = z.infer<typeof schemaDoNovoUsuario>

/** Perfis marcados, na ordem da API. */
export function paraPerfis(marcados: Record<PerfilMarcavel, boolean>): PerfilMarcavel[] {
  return MARCAVEIS.filter((p) => marcados[p])
}

export type Situacao = NonNullable<UsuarioDaEquipe['situacao']>

export function linhaDoUsuario(u: UsuarioDaEquipe) {
  const perfis = (u.perfis ?? []).filter((p) => p !== 'CLIENTE')
  return {
    id: u.id ?? 0,
    nome: u.nome ?? '',
    voce: u.voce === true,
    telefone: formatarTelefone(u.telefone ?? ''),
    perfis: ORDEM.filter((p) => perfis.includes(p)).map((p) => textos.perfis[p]),
    situacao: (u.situacao ?? 'ATIVO') as Situacao,
  }
}

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textos.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

export function useEquipeVM() {
  const [mostrarDesativados, setMostrarDesativados] = useState(false)
  const consulta = useEquipe()
  const [painel, setPainel] = useState<{ aberto: boolean; id: number | null }>({
    aberto: false,
    id: null,
  })
  const todos = consulta.data ?? []
  return {
    linhas: todos
      .filter((u) => mostrarDesativados || u.situacao !== 'DESATIVADO')
      .map(linhaDoUsuario),
    carregando: consulta.isPending,
    erro: consulta.isError,
    mostrarDesativados,
    setMostrarDesativados,
    painelAberto: painel.aberto,
    usuarioEmEdicao: todos.find((u) => u.id === painel.id) ?? null,
    abrirNovo: () => setPainel({ aberto: true, id: null }),
    abrirEdicao: (id: number) => setPainel({ aberto: true, id }),
    fechar: () => setPainel((p) => ({ ...p, aberto: false })),
  }
}

export type EquipeVM = ReturnType<typeof useEquipeVM>

/** Novo usuário: nome, telefone e perfis. */
export function useNovoUsuarioVM(aoFechar: () => void) {
  const criar = useCriarUsuario()
  const form = useForm<DadosDoNovoUsuario>({
    resolver: zodResolver(schemaDoNovoUsuario),
    defaultValues: { nome: '', telefone: '', perfis: { ADMIN: false, ATENDENTE: true } },
  })
  const salvar = form.handleSubmit(async (dados) => {
    try {
      await criar.mutateAsync({
        nome: dados.nome.trim(),
        telefone: dados.telefone.trim(),
        perfis: paraPerfis(dados.perfis),
      })
      toast.success(textos.criado)
      aoFechar()
    } catch (erro) {
      const porCampo = errosDeCampo(erro)
      let algum = false
      for (const campo of ['nome', 'telefone'] as const) {
        if (porCampo[campo]) {
          form.setError(campo, { type: 'api', message: porCampo[campo] })
          algum = true
        }
      }
      if (!algum) avisar(erro)
    }
  })
  return { form, salvar, salvando: form.formState.isSubmitting }
}

export type NovoUsuarioVM = ReturnType<typeof useNovoUsuarioVM>

/** Editar: perfis e situação. A própria conta não tira o Admin nem se desativa. */
export function useEdicaoDeUsuarioVM(usuario: UsuarioDaEquipe, aoFechar: () => void) {
  const id = usuario.id ?? 0
  const perfis = usuario.perfis ?? []
  const voce = usuario.voce === true
  const barbeiro = perfis.includes('BARBEIRO')
  const mudar = useMudarPerfis()
  const ativacao = useAtivacaoDoUsuario()
  const [confirmaDesativacao, setConfirmaDesativacao] = useState(false)
  const form = useForm<{ perfis: Record<PerfilMarcavel, boolean> }>({
    resolver: zodResolver(
      z.object({
        perfis: barbeiro
          ? z.object({ ADMIN: z.boolean(), ATENDENTE: z.boolean() })
          : perfisMarcados,
      }),
    ),
    defaultValues: {
      perfis: { ADMIN: perfis.includes('ADMIN'), ATENDENTE: perfis.includes('ATENDENTE') },
    },
  })
  const salvar = form.handleSubmit(async (dados) => {
    try {
      await mudar.mutateAsync({ id, perfis: paraPerfis(dados.perfis) })
      toast.success(textos.salvo)
      aoFechar()
    } catch (erro) {
      avisar(erro)
    }
  })
  const situacao = (usuario.situacao ?? 'ATIVO') as Situacao
  const ativo = situacao !== 'DESATIVADO'
  return {
    linha: linhaDoUsuario(usuario),
    form,
    salvar,
    salvando: form.formState.isSubmitting,
    barbeiro,
    adminTravado: voce && perfis.includes('ADMIN'),
    aguardando: situacao === 'AGUARDANDO_PRIMEIRO_ACESSO',
    ativo,
    podeDesativar: !voce,
    confirmaDesativacao,
    alternandoSituacao: ativacao.isPending,
    // Desativar pede um segundo clique; reativar é direto.
    alternarSituacao: async () => {
      if (ativo && !confirmaDesativacao) {
        setConfirmaDesativacao(true)
        return
      }
      try {
        await ativacao.mutateAsync({ id, ativo: !ativo })
        toast.success(ativo ? textos.desativado : textos.reativado)
        setConfirmaDesativacao(false)
      } catch (erro) {
        avisar(erro)
      }
    },
  }
}

export type EdicaoDeUsuarioVM = ReturnType<typeof useEdicaoDeUsuarioVM>
