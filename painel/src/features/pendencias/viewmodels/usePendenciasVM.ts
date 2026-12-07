// Pendências (painel-v1.md, telas 10 a 12): abas com contador e uma ação por linha. A aba e a
// página ficam na URL; a unidade é a do topo ("Todas as unidades" = sem filtro).
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { formatarDataHora, formatarDinheiro, formatarHora } from '@bladeflow/dominio'
import { useCancelarAgendamento, type Agendamento } from '@/features/agenda/model/agenda'
import { useCorrecaoDeStatus } from '@/features/agenda/viewmodels/useCorrecaoDeStatus'
import { textos as textosDaAgenda } from '@/features/agenda/textos'
import { textoDoErro } from '@/lib/erros'
import {
  TAMANHO_DA_PAGINA,
  useAtribuirBarbeiro,
  useBarbeirosParaAtribuir,
  useContagemDePendencias,
  useNaoAtualizado,
  useSemBarbeiro,
  useSemPagamento,
} from '../model/pendencias'
import { textos } from '../textos'

export const ABAS = ['sem-pagamento', 'nao-atualizado', 'sem-barbeiro'] as const
export type Aba = (typeof ABAS)[number]

function avisar(erro: unknown) {
  const texto = textoDoErro(erro, textosDaAgenda.erros)
  toast.error(texto.titulo, { description: texto.mensagem })
}

const quando = (a: Agendamento) =>
  `${formatarDataHora(a.inicio ?? '')}–${formatarHora(a.fim ?? '')}`
const servicos = (a: Agendamento) => (a.itens ?? []).map((i) => i.nome).join(', ')
const barbeiroEUnidade = (a: Agendamento) =>
  [a.barbeiroNome ?? textos.semBarbeiro, a.unidadeNome].filter(Boolean).join(' · ')
const creditoOuValor = (a: Agendamento) => {
  const coberto = (a.itens ?? []).some((i) => i.coberto)
  const devido = a.valorDevido ?? '0.00'
  if (coberto && devido === '0.00') return textos.creditoReservado
  return coberto
    ? `${textos.creditoReservado} + ${formatarDinheiro(devido)}`
    : formatarDinheiro(devido)
}

function paginacao(pagina: number, total: number, irPara: (p: number) => void) {
  const paginas = Math.max(1, Math.ceil(total / TAMANHO_DA_PAGINA))
  return {
    texto: textos.pagina(pagina + 1, paginas),
    anterior: pagina > 0 ? () => irPara(pagina - 1) : undefined,
    proxima: pagina + 1 < paginas ? () => irPara(pagina + 1) : undefined,
    visivel: paginas > 1,
  }
}

export function usePendenciasVM() {
  const [parametros, setParametros] = useSearchParams()
  const abaDaUrl = parametros.get('aba')
  const aba: Aba = (ABAS as readonly string[]).includes(abaDaUrl ?? '')
    ? (abaDaUrl as Aba)
    : 'sem-pagamento'
  const pagina = Math.max(0, Number(parametros.get('pagina')) || 0)
  const unidadeId = Number(parametros.get('unidade')) || null

  const contagem = useContagemDePendencias(unidadeId)
  const semPagamento = useSemPagamento(unidadeId, pagina, aba === 'sem-pagamento')
  const naoAtualizado = useNaoAtualizado(unidadeId, pagina, aba === 'nao-atualizado')
  const semBarbeiro = useSemBarbeiro(unidadeId, aba === 'sem-barbeiro')

  // Página vazia com pendências em outras páginas (último item resolvido, troca de unidade):
  // volta para a última página válida.
  const totalDaAba =
    aba === 'sem-pagamento'
      ? semPagamento.data?.agendamentos?.total
      : aba === 'nao-atualizado'
        ? naoAtualizado.data?.total
        : undefined
  const itensDaAba =
    aba === 'sem-pagamento'
      ? semPagamento.data?.agendamentos?.itens
      : aba === 'nao-atualizado'
        ? naoAtualizado.data?.itens
        : undefined
  const ultimaPagina =
    totalDaAba != null ? Math.max(0, Math.ceil(totalDaAba / TAMANHO_DA_PAGINA) - 1) : null
  const paginaVazia = pagina > 0 && itensDaAba != null && itensDaAba.length === 0
  useEffect(() => {
    if (!paginaVazia || ultimaPagina == null) return
    setParametros(
      (atual) => {
        const p = new URLSearchParams(atual)
        if (ultimaPagina > 0) p.set('pagina', String(Math.min(ultimaPagina, pagina - 1)))
        else p.delete('pagina')
        return p
      },
      { replace: true },
    )
  }, [paginaVazia, ultimaPagina, pagina, setParametros])

  // Ações das linhas
  const [registrando, setRegistrando] = useState<number | null>(null)
  const [corrigindo, setCorrigindo] = useState<Agendamento | undefined>(undefined)
  const correcao = useCorrecaoDeStatus(corrigindo)
  const [atribuindo, setAtribuindo] = useState<number | null>(null)
  const [barbeiro, setBarbeiro] = useState('')
  const [confirmaCancelamento, setConfirmaCancelamento] = useState(false)
  const opcoes = useBarbeirosParaAtribuir(atribuindo)
  const atribuir = useAtribuirBarbeiro()
  const cancelar = useCancelarAgendamento()

  const mudarUrl = (novos: Record<string, string | null>) =>
    setParametros((atual) => {
      const p = new URLSearchParams(atual)
      for (const [k, v] of Object.entries(novos)) {
        if (v == null) p.delete(k)
        else p.set(k, v)
      }
      return p
    })
  const irPara = (p: number) => mudarUrl({ pagina: p > 0 ? String(p) : null })

  const c = contagem.data
  const pendenciaSemBarbeiro = (semBarbeiro.data ?? []).find(
    (p) => p.agendamento?.id === atribuindo,
  )
  const ag = pendenciaSemBarbeiro?.agendamento

  return {
    aba,
    escolherAba: (id: string) => mudarUrl({ aba: id, pagina: null }),
    tentarDeNovo: () =>
      void (aba === 'sem-pagamento'
        ? semPagamento.refetch()
        : aba === 'nao-atualizado'
          ? naoAtualizado.refetch()
          : semBarbeiro.refetch()),
    abas: [
      { id: 'sem-pagamento', rotulo: textos.abas.semPagamento, contador: c?.semPagamento ?? 0 },
      { id: 'nao-atualizado', rotulo: textos.abas.naoAtualizado, contador: c?.naoAtualizado ?? 0 },
      { id: 'sem-barbeiro', rotulo: textos.abas.semBarbeiro, contador: c?.semBarbeiro ?? 0 },
    ],
    carregando:
      aba === 'sem-pagamento'
        ? semPagamento.isPending
        : aba === 'nao-atualizado'
          ? naoAtualizado.isPending
          : semBarbeiro.isPending,
    erro:
      aba === 'sem-pagamento'
        ? semPagamento.isError
        : aba === 'nao-atualizado'
          ? naoAtualizado.isError
          : semBarbeiro.isError,

    semPagamento: {
      aReceber: formatarDinheiro(semPagamento.data?.aReceber ?? '0.00'),
      linhas: (semPagamento.data?.agendamentos?.itens ?? []).map((a) => ({
        id: String(a.id),
        atendimento: quando(a),
        cliente: a.clienteNome ?? '',
        barbeiroUnidade: barbeiroEUnidade(a),
        servicos: servicos(a),
        valorDevido: formatarDinheiro(a.valorDevido ?? '0.00'),
      })),
      paginacao: paginacao(pagina, semPagamento.data?.agendamentos?.total ?? 0, irPara),
      registrar: (id: string) => setRegistrando(Number(id)),
    },
    registrando,
    fecharRegistro: () => setRegistrando(null),

    naoAtualizado: {
      linhas: (naoAtualizado.data?.itens ?? []).map((a) => ({
        id: String(a.id),
        celulas: [
          quando(a),
          a.clienteNome ?? '',
          barbeiroEUnidade(a),
          textos.situacaoNaoAtualizado,
          creditoOuValor(a),
        ],
      })),
      paginacao: paginacao(pagina, naoAtualizado.data?.total ?? 0, irPara),
      corrigir: (id: string) => {
        setCorrigindo((naoAtualizado.data?.itens ?? []).find((a) => String(a.id) === id))
        correcao.abrir()
      },
    },
    correcao,

    semBarbeiro: {
      linhas: (semBarbeiro.data ?? []).map((p) => ({
        id: String(p.agendamento?.id),
        celulas: [
          p.agendamento ? quando(p.agendamento) : '',
          p.agendamento?.clienteNome ?? '',
          textos.origem(p.barbeiroAnteriorNome ?? null, p.motivo ?? null),
          p.agendamento ? servicos(p.agendamento) : '',
          formatarDinheiro(p.agendamento?.total ?? '0.00'),
        ],
      })),
      atribuir: (id: string) => {
        setBarbeiro('')
        setConfirmaCancelamento(false)
        setAtribuindo(Number(id))
      },
    },
    atribuicao: {
      aberto: atribuindo != null,
      fechar: () => setAtribuindo(null),
      subtitulo: ag ? `${ag.clienteNome} · ${quando(ag)} · ${servicos(ag)}` : '',
      motivo: pendenciaSemBarbeiro
        ? textos.origem(
            pendenciaSemBarbeiro.barbeiroAnteriorNome ?? null,
            pendenciaSemBarbeiro.motivo ?? null,
          )
        : '',
      carregando: opcoes.isPending,
      erro: opcoes.isError,
      tentarDeNovo: () => void opcoes.refetch(),
      barbeirosLivres: (opcoes.data?.livres ?? []).map((b) => ({
        id: String(b.id),
        nome: b.nome ?? '',
        descricao: textos.atendimentosNoDia(b.atendimentosNoDia ?? 0),
      })),
      quemNaoAparece: (opcoes.data?.foraDaLista ?? []).length
        ? textos.quemNaoAparece(
            (opcoes.data?.foraDaLista ?? []).map((f) => `${f.nome} (${f.porque})`).join(', '),
          )
        : '',
      selecionado: barbeiro,
      escolher: setBarbeiro,
      salvando: atribuir.isPending || cancelar.isPending,
      confirmaCancelamento,
      atribuir: async () => {
        if (atribuindo == null || !barbeiro) return
        try {
          await atribuir.mutateAsync({ id: atribuindo, barbeiroId: Number(barbeiro) })
          toast.success(textos.atribuido)
          setAtribuindo(null)
        } catch (erro) {
          avisar(erro)
        }
      },
      // Primeiro clique pede confirmação; o segundo cancela (o crédito volta: é da barbearia).
      cancelarPelaBarbearia: async () => {
        if (atribuindo == null) return
        if (!confirmaCancelamento) {
          setConfirmaCancelamento(true)
          return
        }
        try {
          await cancelar.mutateAsync({
            id: atribuindo,
            motivo: 'BARBEARIA',
            devolverMesmoAssim: false,
          })
          toast.success(textos.canceladoPelaBarbearia)
          setAtribuindo(null)
        } catch (erro) {
          avisar(erro)
        }
      },
    },
  }
}

export type PendenciasVM = ReturnType<typeof usePendenciasVM>
