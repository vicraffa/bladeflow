// As três visões dos Relatórios, só apresentação.
import { Link } from 'react-router'
import { textos } from '../textos'
import type { useAssinaturasVM, useCaixaVM, useProducaoVM } from '../viewmodels/visoes'
import { Cartoes, EstadoDoRelatorio, TabelaDoRelatorio } from './comum'

export function VisaoDoCaixa({ vm }: { vm: ReturnType<typeof useCaixaVM> }) {
  const t = textos.caixa
  return (
    <EstadoDoRelatorio {...vm}>
      <div className="flex flex-col gap-6">
        <Cartoes cartoes={vm.cartoes} />
        {vm.porForma.length > 0 && (
          <ul className="flex flex-wrap gap-2" aria-label="Por forma">
            {vm.porForma.map((f) => (
              <li
                key={f.forma}
                className="flex items-baseline gap-2 rounded-full border border-border px-3 py-1 text-sm"
              >
                <span className="font-medium">{f.forma}</span>
                <span className="tabular-nums">{f.total}</span>
                <span className="text-xs text-muted-foreground">{f.detalhe}</span>
              </li>
            ))}
          </ul>
        )}
        <TabelaDoRelatorio
          colunas={t.colunas}
          numericasAPartirDe={3}
          vazio={textos.vazio}
          linhas={vm.linhas.map((l) => ({
            id: l.id,
            celulas: [
              l.data,
              l.unidade,
              l.forma,
              l.atendimentos,
              l.assinaturas,
              l.total,
              l.gorjeta,
            ],
          }))}
        />
      </div>
    </EstadoDoRelatorio>
  )
}

export function VisaoDaProducao({ vm }: { vm: ReturnType<typeof useProducaoVM> }) {
  const t = textos.producao
  return (
    <EstadoDoRelatorio {...vm}>
      <div className="flex flex-col gap-6">
        <Cartoes cartoes={vm.cartoes} />
        <TabelaDoRelatorio
          colunas={t.colunas}
          numericasAPartirDe={2}
          vazio={textos.vazio}
          linhas={vm.linhas.map((l) => ({
            id: l.id,
            celulas: [
              l.barbeiro,
              l.unidade,
              l.atendimentos,
              l.avulso,
              l.assinatura,
              l.total,
              l.gorjeta,
            ],
          }))}
        />
        {vm.dias.length > 1 && (
          <TabelaDoRelatorio
            titulo={t.porDia}
            colunas={t.colunasDoDia}
            numericasAPartirDe={1}
            vazio={textos.vazio}
            linhas={vm.dias.map((d) => ({
              id: d.id,
              celulas: [d.data, d.atendimentos, d.avulso, d.assinatura, d.total, d.gorjeta],
            }))}
          />
        )}
      </div>
    </EstadoDoRelatorio>
  )
}

export function VisaoDasAssinaturas({ vm }: { vm: ReturnType<typeof useAssinaturasVM> }) {
  const t = textos.assinaturas
  return (
    <EstadoDoRelatorio {...vm}>
      <div className="flex flex-col gap-6">
        <Cartoes cartoes={vm.cartoes} />
        <TabelaDoRelatorio
          titulo={t.porPlano}
          colunas={t.colunas}
          numericasAPartirDe={1}
          vazio={textos.vazio}
          linhas={vm.planos.map((p) => ({
            id: p.id,
            celulas: [p.plano, p.ativas, p.vendidas, p.renovadas, p.canceladas, p.receita],
          }))}
        />
        <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
          <TabelaDoRelatorio
            titulo={t.vencendo}
            colunas={t.colunasVencendo}
            numericasAPartirDe={3}
            vazio={t.semVencendo}
            linhas={vm.vencendo.map((v) => ({
              id: v.id,
              celulas: [
                <Link
                  key="cliente"
                  to={v.linkDaFicha}
                  className="underline-offset-4 hover:underline"
                >
                  {v.cliente}
                </Link>,
                v.cancelamentoAgendado ? `${v.plano} · ${t.cancelamentoAgendado}` : v.plano,
                v.ultimoDia,
              ],
            }))}
          />
          <TabelaDoRelatorio
            titulo={t.creditos}
            colunas={t.colunasCreditos}
            numericasAPartirDe={1}
            vazio={t.semCreditos}
            linhas={vm.creditos.map((c) => ({
              id: c.id,
              celulas: [c.servico, c.usados, c.reservados, c.total],
            }))}
          />
        </div>
      </div>
    </EstadoDoRelatorio>
  )
}
