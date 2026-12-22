// Meu faturamento (`/meu-faturamento`, só BARBEIRO; rodada 4): a produção dele no período, pela
// mesma rota dos Relatórios (a API prende o barbeiro ao próprio cadastro, ADR-0028).
import {
  BarraDoPeriodo,
  Cartoes,
  EstadoDoRelatorio,
  TabelaDoRelatorio,
  textosDosRelatorios as textos,
  useFiltroDoRelatorio,
  useProducaoVM,
} from '@/features/relatorios'

const AJUDA =
  'Seus atendimentos concluídos no período. Assinatura pelo preço do serviço com você na reserva; avulso já com o desconto. Gorjetas à parte.'

export function PaginaDoMeuFaturamento() {
  const periodo = useFiltroDoRelatorio()
  const vm = useProducaoVM(periodo.filtro)
  const t = textos.producao
  return (
    <div className="mx-auto flex w-full max-w-4xl flex-col gap-4">
      <BarraDoPeriodo vm={periodo} csv={vm.csv} ajuda={AJUDA} />
      <EstadoDoRelatorio {...vm}>
        <div className="flex flex-col gap-6">
          <Cartoes cartoes={vm.cartoes} />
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
        </div>
      </EstadoDoRelatorio>
    </div>
  )
}
