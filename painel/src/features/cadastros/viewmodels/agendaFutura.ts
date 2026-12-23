// Prévia da agenda futura nas mudanças de barbeiro (P12, P14, P36): consulta os afetados, aplica direto sem afetados e pede confirmação com a lista quando há.
import { useState } from 'react'
import { formatarDataHora, formatarHora } from '@bladeflow/dominio'
import { ErroDaApi } from '@/lib/erros'
import type { Afetado } from '../model/cadastros'
import { textos } from '../textos'

const t = textos.barbeiros

export interface PedidoDeMudanca {
  titulo: string
  rotuloConfirmar: string
  previa: () => Promise<Afetado[]>
  aplicar: (idsPrevia: number[] | undefined) => Promise<unknown>
  aoAplicar: () => void
  aoFalhar: (erro: unknown) => void
}

function ehConfirmacao(erro: unknown): boolean {
  return erro instanceof ErroDaApi && erro.codigo === 'CONFIRMACAO_NECESSARIA'
}

async function lerPrevia(p: PedidoDeMudanca): Promise<Afetado[] | null> {
  try {
    return await p.previa()
  } catch (erro) {
    p.aoFalhar(erro)
    return null
  }
}

export function useConfirmacaoDaAgendaFutura() {
  const [pedido, setPedido] = useState<PedidoDeMudanca | null>(null)
  const [afetados, setAfetados] = useState<Afetado[]>([])
  const [mudou, setMudou] = useState(false)
  const [ocupado, setOcupado] = useState(false)

  const abrir = (p: PedidoDeMudanca, lista: Afetado[], agendaMudou: boolean) => {
    setPedido(p)
    setAfetados(lista)
    setMudou(agendaMudou)
  }

  const limpar = () => {
    setPedido(null)
    setAfetados([])
    setMudou(false)
  }

  // Durante a confirmação, o pedido de fechar (Voltar, Esc ou clique fora) é ignorado.
  const fechar = () => {
    if (ocupado) return
    limpar()
  }

  const iniciar = async (p: PedidoDeMudanca) => {
    setOcupado(true)
    try {
      const lista = await lerPrevia(p)
      if (lista === null) return
      if (lista.length > 0) {
        abrir(p, lista, false)
        return
      }
      try {
        await p.aplicar(undefined)
      } catch (erro) {
        if (!ehConfirmacao(erro)) {
          p.aoFalhar(erro)
          return
        }
        // Surgiram afetados entre a prévia e a mudança: abre o diálogo com a lista nova.
        try {
          abrir(p, await p.previa(), true)
        } catch (outro) {
          p.aoFalhar(outro)
        }
        return
      }
      p.aoAplicar()
    } finally {
      setOcupado(false)
    }
  }

  const confirmar = async () => {
    if (!pedido) return
    const atual = pedido
    setOcupado(true)
    try {
      try {
        await atual.aplicar(afetados.map((a) => a.agendamentoId ?? 0))
      } catch (erro) {
        if (!ehConfirmacao(erro)) {
          limpar()
          atual.aoFalhar(erro)
          return
        }
        // A agenda mudou enquanto o admin revisava: mostra a lista nova e pede confirmação de novo.
        try {
          const nova = await atual.previa()
          if (nova.length > 0) {
            setAfetados(nova)
            setMudou(true)
            return
          }
          await atual.aplicar(undefined)
        } catch (outro) {
          limpar()
          atual.aoFalhar(outro)
          return
        }
      }
      limpar()
      atual.aoAplicar()
    } finally {
      setOcupado(false)
    }
  }

  return {
    aberto: pedido !== null,
    titulo: pedido?.titulo ?? '',
    rotuloConfirmar: pedido?.rotuloConfirmar ?? '',
    quantos: t.previa.quantos(afetados.length),
    itens: afetados.map((a) => ({
      id: a.agendamentoId ?? 0,
      quando: a.inicio && a.fim ? `${formatarDataHora(a.inicio)}–${formatarHora(a.fim)}` : '',
      cliente: a.clienteNome ?? '',
      servicos: (a.servicos ?? []).join(', '),
    })),
    mudou,
    ocupado,
    iniciar,
    confirmar,
    fechar,
  }
}

export type ConfirmacaoDaAgendaFutura = ReturnType<typeof useConfirmacaoDaAgendaFutura>
