// Lista de clientes (`/clientes`): busca com espera curta, filtro de assinatura e página na URL.
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { formatarDataHora, formatarTelefone } from '@bladeflow/dominio'
import {
  BUSCA_MINIMA,
  TAMANHO_DA_PAGINA,
  useClientes,
  type ClienteDaLista,
  type FiltroDeAssinatura,
} from '../model/clientes'
import { textos } from '../textos'

export const ESPERA_DA_BUSCA_MS = 300
const FILTROS: readonly FiltroDeAssinatura[] = ['COM', 'SEM', 'EXPIRADA']

export interface LinhaDeCliente {
  id: string
  nome: string
  telefone: string
  assinatura: string
  semAssinatura: boolean
  semAcessoAoApp: boolean
  ultimoAtendimento: string
  proximoAgendamento: string
  linkDaFicha: string
}

export function linhaDeCliente(c: ClienteDaLista): LinhaDeCliente {
  const a = c.assinatura
  return {
    id: String(c.id),
    nome: c.nome ?? '',
    telefone: formatarTelefone(c.telefone ?? ''),
    assinatura: a
      ? `${a.planoNome} · ${textos.situacao(a.situacao, a.validoAte ?? '')}`
      : textos.semAssinatura,
    semAssinatura: !a,
    semAcessoAoApp: !c.acessoAoApp,
    ultimoAtendimento: c.ultimoAtendimento ? formatarDataHora(c.ultimoAtendimento) : textos.nenhum,
    proximoAgendamento: c.proximoAgendamento
      ? formatarDataHora(c.proximoAgendamento)
      : textos.nenhum,
    linkDaFicha: `/clientes/${c.id}`,
  }
}

export function useClientesVM() {
  const [parametros, setParametros] = useSearchParams()
  const buscaDaUrl = parametros.get('busca') ?? ''
  const filtroDaUrl = parametros.get('assinatura')
  const filtro = (FILTROS as readonly string[]).includes(filtroDaUrl ?? '')
    ? (filtroDaUrl as FiltroDeAssinatura)
    : null
  const pagina = Math.max(0, Number(parametros.get('pagina')) || 0)
  const [texto, setTexto] = useState(buscaDaUrl)

  const limpo = texto.trim()
  const curta = limpo.length > 0 && limpo.length < BUSCA_MINIMA
  const valida = curta ? '' : limpo

  // A busca vai para a URL depois de uma pausa na digitação; a página volta para a primeira.
  useEffect(() => {
    if (valida === buscaDaUrl) return
    const espera = setTimeout(() => {
      setParametros(
        (atual) => {
          const p = new URLSearchParams(atual)
          if (valida) p.set('busca', valida)
          else p.delete('busca')
          p.delete('pagina')
          return p
        },
        { replace: true },
      )
    }, ESPERA_DA_BUSCA_MS)
    return () => clearTimeout(espera)
  }, [valida, buscaDaUrl, setParametros])

  const consulta = useClientes(buscaDaUrl, filtro, pagina)
  const total = consulta.data?.total ?? 0
  const paginas = Math.max(1, Math.ceil(total / TAMANHO_DA_PAGINA))

  const irPara = (p: number) =>
    setParametros((atual) => {
      const n = new URLSearchParams(atual)
      if (p > 0) n.set('pagina', String(p))
      else n.delete('pagina')
      return n
    })

  return {
    texto,
    setTexto,
    ajudaDaBusca: curta ? textos.buscaCurta : undefined,
    filtro: filtro ?? 'TODOS',
    filtros: (['TODOS', ...FILTROS] as const).map((f) => ({ id: f, rotulo: textos.filtros[f] })),
    escolherFiltro: (f: string) =>
      setParametros((atual) => {
        const p = new URLSearchParams(atual)
        if (f === 'TODOS') p.delete('assinatura')
        else p.set('assinatura', f)
        p.delete('pagina')
        return p
      }),
    carregando: consulta.isPending,
    erro: consulta.isError,
    tentarDeNovo: () => void consulta.refetch(),
    total: textos.total(total),
    linhas: (consulta.data?.itens ?? []).map(linhaDeCliente),
    vazio: buscaDaUrl || filtro ? textos.vazio : textos.vazioSemFiltro,
    paginacao: {
      texto: textos.pagina(pagina + 1, paginas),
      anterior: pagina > 0 ? () => irPara(pagina - 1) : undefined,
      proxima: pagina + 1 < paginas ? () => irPara(pagina + 1) : undefined,
      visivel: paginas > 1,
    },
  }
}

export type ClientesVM = ReturnType<typeof useClientesVM>
