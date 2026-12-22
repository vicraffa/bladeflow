// Correção do NAO_ATUALIZADO (P35), usada no detalhe e nas Pendências. Já passou do horário:
// cancelar pelo cliente fica sempre fora do prazo, e só o ADMIN pode devolver o crédito mesmo
// assim, se houver crédito.
import { useState } from 'react'
import { toast } from 'sonner'
import { formatarHora } from '@bladeflow/dominio'
import { textoDoErro } from '@/lib/erros'
import { useMe } from '@/shared/model/sessao'
import type { Agendamento } from '@/shared/model/agendamento'
import { useMudarStatus, type MudancaDeStatus } from '../model/agenda'
import { textos } from '../textos'

const t = textos.detalheVM
export type Correcao = keyof typeof t.opcoes

export function useCorrecaoDeStatus(a: Agendamento | undefined) {
  const me = useMe()
  const mudar = useMudarStatus()
  const [aberta, setAberta] = useState(false)
  const [correcao, setCorrecao] = useState<Correcao | ''>('')
  const [devolver, setDevolver] = useState(false)

  const ehAdmin = (me.data?.perfis ?? []).includes('ADMIN')
  const podeDevolver = ehAdmin && correcao === 'CLIENTE' && (a?.itens ?? []).some((i) => i.coberto)
  const horario = a ? `${formatarHora(a.inicio ?? '')}–${formatarHora(a.fim ?? '')}` : ''

  return {
    abrir: () => {
      setCorrecao('')
      setDevolver(false)
      setAberta(true)
    },
    aberto: aberta,
    fechar: () => setAberta(false),
    subtitulo: a ? `${a.clienteNome} · ${horario} · ${a.barbeiroNome ?? t.semBarbeiro}` : '',
    opcoes: (Object.keys(t.opcoes) as Correcao[]).map((k) => ({ id: k, ...t.opcoes[k] })),
    selecionada: correcao,
    escolher: (k: string) => {
      setCorrecao(k as Correcao)
      setDevolver(false)
    },
    podeDevolverMesmoAssim: podeDevolver,
    devolverMesmoAssim: devolver,
    setDevolverMesmoAssim: setDevolver,
    salvando: mudar.isPending,
    salvar: async () => {
      if (!correcao || !a?.id) return
      const mudanca: MudancaDeStatus =
        correcao === 'CLIENTE' || correcao === 'BARBEARIA'
          ? {
              status: 'CANCELADO',
              motivo: correcao,
              ...(podeDevolver && devolver ? { devolverMesmoAssim: true } : {}),
            }
          : { status: correcao }
      try {
        await mudar.mutateAsync({ id: a.id, mudanca })
        toast.success(t.corrigido)
        setAberta(false)
      } catch (erro) {
        const texto = textoDoErro(erro, textos.erros)
        toast.error(texto.titulo, { description: texto.mensagem })
      }
    },
  }
}

export type CorrecaoDeStatusVM = ReturnType<typeof useCorrecaoDeStatus>
