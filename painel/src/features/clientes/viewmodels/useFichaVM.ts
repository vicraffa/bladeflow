// Ficha do cliente (`/clientes/:id`): dados e observações editáveis, assinatura com o ciclo atual
// e os saldos, histórico de atendimentos e de ciclos.
import { useState } from 'react'
import { toast } from 'sonner'
import {
  formatarData,
  formatarDataHora,
  formatarDinheiro,
  formatarHora,
  formatarTelefone,
} from '@bladeflow/dominio'
import { textos as textosDaAgenda } from '@/features/agenda/textos'
import { textos as textosDoPagamento } from '@/features/pagamento/textos'
import { ErroDaApi, textoDoErro } from '@/lib/erros'
import {
  OBSERVACOES_MAXIMO,
  TAMANHO_DO_HISTORICO,
  useAssinaturaDoCliente,
  useCiclos,
  useEditarCliente,
  useFicha,
  useHistoricoDoCliente,
  type Ciclo,
  type FichaDoCliente,
} from '../model/clientes'
import { textos } from '../textos'

const t = textos.ficha
const NOME_MAXIMO = 120

/** O último dia válido: `fim` é exclusivo (SPEC 4.4). */
const periodo = (c: Ciclo) => `${formatarData(c.inicio ?? '')} a ${formatarData(c.validoAte ?? '')}`

function saldos(c: Ciclo | undefined, maxFuturos: number) {
  return (c?.saldos ?? []).map((s) => ({
    id: String(s.servicoId),
    nome: s.nome ?? '',
    ilimitado: s.total == null,
    resumo:
      s.total == null
        ? [t.usado(s.usado ?? 0), t.reservado(s.reservado ?? 0), t.ilimitado(maxFuturos)]
        : [
            t.usado(s.usado ?? 0),
            t.reservado(s.reservado ?? 0),
            t.disponivel(s.disponivel ?? 0, s.total),
          ],
  }))
}

export function useFichaVM(id: number) {
  const ficha = useFicha(id)
  const assinatura = useAssinaturaDoCliente(id)
  const a = assinatura.data ?? null
  const ciclos = useCiclos(a?.id ?? null)
  const [pagina, setPagina] = useState(0)
  const historico = useHistoricoDoCliente(id, pagina)
  const totalDoHistorico = historico.data?.total ?? 0
  const paginas = Math.max(1, Math.ceil(totalDoHistorico / TAMANHO_DO_HISTORICO))

  const atual = a?.cicloAtual
  return {
    carregando: ficha.isPending,
    naoEncontrado: ficha.error instanceof ErroDaApi && ficha.error.status === 404,
    erro: ficha.isError,
    tentarDeNovo: () => void ficha.refetch(),
    ficha: ficha.data,
    cabecalho: ficha.data
      ? {
          nome: ficha.data.nome ?? '',
          telefone: formatarTelefone(ficha.data.telefone ?? ''),
          semAcessoAoApp: !ficha.data.acessoAoApp,
        }
      : null,

    assinatura: {
      carregando: assinatura.isPending,
      erro: assinatura.isError,
      tentarDeNovo: () => void assinatura.refetch(),
      existe: a != null,
      plano: a?.planoNome ?? '',
      situacao: a ? textos.situacao(a.situacao, a.validoAte ?? '') : '',
      ciclo: atual
        ? t.cicloAtual(
            atual.numero ?? 0,
            formatarData(atual.inicio ?? ''),
            formatarData(atual.validoAte ?? ''),
          )
        : a && (a.status === 'ATIVA' || a.situacao === 'RENOVADA')
          ? t.semCicloAtual
          : '',
      cicloFuturo: a?.cicloFuturo
        ? t.cicloFuturo(a.cicloFuturo.numero ?? 0, formatarData(a.cicloFuturo.inicio ?? ''))
        : '',
      saldos: saldos(atual, a?.maxAgendamentosFuturos ?? 0),
      dados: a,
      ultimoCiclo: ciclos.data?.[0],
    },

    atendimentos: {
      carregando: historico.isPending,
      erro: historico.isError,
      tentarDeNovo: () => void historico.refetch(),
      linhas: (historico.data?.itens ?? []).map((ag) => ({
        id: String(ag.id),
        data: `${formatarDataHora(ag.inicio ?? '')}–${formatarHora(ag.fim ?? '')}`,
        servicos: (ag.itens ?? []).map((i) => i.nome).join(', '),
        barbeiroUnidade: [ag.barbeiroNome ?? t.semBarbeiro, ag.unidadeNome]
          .filter(Boolean)
          .join(' · '),
        status: ag.status ? textosDaAgenda.status[ag.status] : '',
        valor: formatarDinheiro(ag.total ?? '0.00'),
        link: `/agenda/${ag.id}`,
      })),
      paginacao: {
        texto: textos.pagina(pagina + 1, paginas),
        anterior: pagina > 0 ? () => setPagina(pagina - 1) : undefined,
        proxima: pagina + 1 < paginas ? () => setPagina(pagina + 1) : undefined,
        visivel: paginas > 1,
      },
    },

    ciclos: {
      visivel: a != null,
      carregando: ciclos.isPending,
      erro: ciclos.isError,
      tentarDeNovo: () => void ciclos.refetch(),
      linhas: (ciclos.data ?? []).map((c) => ({
        id: String(c.id),
        ciclo: c,
        corrigivel: c.pagamento != null,
        numero: `Ciclo ${c.numero}`,
        periodo: periodo(c),
        preco: formatarDinheiro(c.precoPago ?? '0.00'),
        pagamento: c.pagamento
          ? t.pagamento(
              textosDoPagamento.formas[c.pagamento.forma ?? 'DINHEIRO'],
              c.pagamento.gorjeta && c.pagamento.gorjeta !== '0.00'
                ? formatarDinheiro(c.pagamento.gorjeta)
                : null,
            )
          : t.semPagamento,
      })),
    },
  }
}

export type FichaVM = ReturnType<typeof useFichaVM>

/** Formulário dos dados: monta com a ficha carregada (a página passa `key` para recomeçar). */
export function useDadosDoClienteVM(ficha: FichaDoCliente) {
  const [nome, setNome] = useState(ficha.nome ?? '')
  const [observacoes, setObservacoes] = useState(ficha.observacoes ?? '')
  const [tentou, setTentou] = useState(false)
  const editar = useEditarCliente(ficha.id ?? 0)

  const nomeLimpo = nome.trim()
  const erroDoNome =
    nomeLimpo.length === 0 || nomeLimpo.length > NOME_MAXIMO ? t.nomeObrigatorio : undefined
  const erroDasObservacoes =
    observacoes.trim().length > OBSERVACOES_MAXIMO ? t.observacoesLongas : undefined
  const mudou = nomeLimpo !== (ficha.nome ?? '') || observacoes.trim() !== (ficha.observacoes ?? '')

  return {
    nome,
    setNome,
    erroDoNome: tentou || nome !== (ficha.nome ?? '') ? erroDoNome : undefined,
    observacoes,
    setObservacoes,
    erroDasObservacoes,
    contador: t.observacoesContador(observacoes.trim().length),
    telefone: formatarTelefone(ficha.telefone ?? ''),
    acesso: ficha.acessoAoApp ? t.comAcesso : t.semAcesso,
    podeSalvar: mudou && !erroDoNome && !erroDasObservacoes && !editar.isPending,
    salvando: editar.isPending,
    salvar: async () => {
      setTentou(true)
      if (erroDoNome || erroDasObservacoes || !mudou) return
      try {
        await editar.mutateAsync({ nome: nomeLimpo, observacoes: observacoes.trim() })
        toast.success(t.salvo)
      } catch (erro) {
        const texto = textoDoErro(erro, textos.erros)
        toast.error(texto.titulo, { description: texto.mensagem })
      }
    },
  }
}

export type DadosDoClienteVM = ReturnType<typeof useDadosDoClienteVM>
