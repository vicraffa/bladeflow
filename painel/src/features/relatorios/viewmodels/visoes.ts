// ViewModels das três visões dos Relatórios: totais em cartões e linhas já formatadas.
import { formatarData, formatarDinheiro } from '@bladeflow/dominio'
import { useMe } from '@/features/sessao/model/sessao'
import {
  enderecoDoCsv,
  useCaixa,
  useProducao,
  useRelatorioDeAssinaturas,
  type FiltroDoRelatorio,
  type Producao,
  type Visao,
} from '../model/relatorios'
import { textos } from '../textos'

const din = (v: string | undefined) => formatarDinheiro(v ?? '0.00')

function estado(
  consulta: { isPending: boolean; isError: boolean; refetch: () => unknown },
  filtro: FiltroDoRelatorio | null,
) {
  return {
    carregando: filtro != null && consulta.isPending,
    erro: consulta.isError,
    tentarDeNovo: () => void consulta.refetch(),
  }
}

/** Abas que o perfil vê (P27): atendente só o caixa; ADMIN as três. */
export function useAbasDosRelatorios(): Visao[] {
  const perfis = useMe().data?.perfis ?? []
  return perfis.includes('ADMIN') ? ['caixa', 'producao', 'assinaturas'] : ['caixa']
}

export function useCaixaVM(filtro: FiltroDoRelatorio | null) {
  const consulta = useCaixa(filtro)
  const c = consulta.data
  const t = textos.caixa
  return {
    ...estado(consulta, filtro),
    csv: filtro ? enderecoDoCsv('caixa', filtro) : null,
    vazio: (c?.linhas ?? []).length === 0,
    cartoes: [
      {
        rotulo: t.total,
        valor: din(c?.totais?.total),
        detalhe: t.pagamentos(c?.totais?.pagamentos ?? 0),
      },
      { rotulo: t.atendimentos, valor: din(c?.totais?.atendimentos) },
      { rotulo: t.assinaturas, valor: din(c?.totais?.assinaturas) },
      { rotulo: t.gorjeta, valor: din(c?.totais?.gorjeta) },
    ],
    porForma: (c?.porForma ?? []).map((f) => ({
      forma: textos.formas[f.forma ?? ''] ?? f.forma ?? '',
      total: din(f.total),
      detalhe: t.pagamentos(f.pagamentos ?? 0),
    })),
    linhas: (c?.linhas ?? []).map((l, i) => ({
      id: `${l.data}-${l.unidadeId}-${l.forma}-${i}`,
      data: formatarData(l.data ?? ''),
      unidade: l.unidade ?? '',
      forma: textos.formas[l.forma ?? ''] ?? l.forma ?? '',
      atendimentos: din(l.atendimentos),
      assinaturas: din(l.assinaturas),
      total: din(l.total),
      gorjeta: din(l.gorjeta),
    })),
  }
}

export function valoresDaProducao(p: Producao | undefined) {
  const t = textos.producao
  return [
    {
      rotulo: t.total,
      valor: din(p?.totais?.total),
      detalhe: t.atendimentos(p?.totais?.atendimentos ?? 0),
    },
    { rotulo: t.avulso, valor: din(p?.totais?.avulso) },
    { rotulo: t.assinatura, valor: din(p?.totais?.assinatura) },
    { rotulo: t.gorjeta, valor: din(p?.totais?.gorjeta) },
  ]
}

export function diasDaProducao(p: Producao | undefined) {
  return (p?.porDia ?? []).map((d) => ({
    id: d.data ?? '',
    data: formatarData(d.data ?? ''),
    atendimentos: String(d.valores?.atendimentos ?? 0),
    avulso: din(d.valores?.avulso),
    assinatura: din(d.valores?.assinatura),
    total: din(d.valores?.total),
    gorjeta: din(d.valores?.gorjeta),
  }))
}

export function useProducaoVM(filtro: FiltroDoRelatorio | null) {
  const consulta = useProducao(filtro)
  const p = consulta.data
  return {
    ...estado(consulta, filtro),
    csv: filtro ? enderecoDoCsv('producao', filtro) : null,
    vazio: (p?.porBarbeiro ?? []).length === 0,
    cartoes: valoresDaProducao(p),
    linhas: (p?.porBarbeiro ?? []).map((b) => ({
      id: `${b.barbeiroId ?? 'sem'}-${b.unidadeId}`,
      barbeiro: b.barbeiro ?? textos.producao.semBarbeiro,
      unidade: b.unidade ?? '',
      atendimentos: String(b.valores?.atendimentos ?? 0),
      avulso: din(b.valores?.avulso),
      assinatura: din(b.valores?.assinatura),
      total: din(b.valores?.total),
      gorjeta: din(b.valores?.gorjeta),
    })),
    dias: diasDaProducao(p),
  }
}

export function useAssinaturasVM(filtro: FiltroDoRelatorio | null) {
  const consulta = useRelatorioDeAssinaturas(filtro)
  const a = consulta.data
  const t = textos.assinaturas
  return {
    ...estado(consulta, filtro),
    csv: filtro ? enderecoDoCsv('assinaturas', filtro) : null,
    cartoes: [
      { rotulo: t.emVigor, valor: String(a?.totais?.ativas ?? 0) },
      { rotulo: t.vendidas, valor: String(a?.totais?.vendidas ?? 0) },
      { rotulo: t.renovadas, valor: String(a?.totais?.renovadas ?? 0) },
      { rotulo: t.canceladas, valor: String(a?.totais?.canceladas ?? 0) },
      { rotulo: t.receita, valor: din(a?.totais?.receita) },
    ],
    planos: (a?.porPlano ?? []).map((p) => ({
      id: String(p.planoId),
      plano: p.plano ?? '',
      ativas: String(p.ativas ?? 0),
      vendidas: String(p.vendidas ?? 0),
      renovadas: String(p.renovadas ?? 0),
      canceladas: String(p.canceladas ?? 0),
      receita: din(p.receita),
    })),
    vencendo: (a?.vencendoNaSemana ?? []).map((v) => ({
      id: String(v.assinaturaId),
      cliente: v.cliente ?? '',
      linkDaFicha: `/clientes/${v.clienteId}`,
      plano: v.plano ?? '',
      ultimoDia: formatarData(v.ultimoDia ?? ''),
      cancelamentoAgendado: v.cancelamentoAgendado === true,
    })),
    creditos: (a?.creditos ?? []).map((c) => ({
      id: String(c.servicoId),
      servico: c.servico ?? '',
      usados: String(c.usados ?? 0),
      reservados: String(c.reservados ?? 0),
      total: c.ilimitado
        ? (c.totalDosCiclos ?? 0) > 0
          ? `${c.totalDosCiclos} + ${t.ilimitado.toLowerCase()}`
          : t.ilimitado
        : String(c.totalDosCiclos ?? 0),
    })),
  }
}
