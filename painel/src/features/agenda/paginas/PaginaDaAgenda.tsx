// Agenda (`/agenda` e `/agenda/:id`). Dia: grade no desktop, lista de um barbeiro por vez no
// celular. Semana e Mês: contagem por dia e barbeiro, e um clique abre o Dia. O detalhe abre como
// painel lateral sobre a agenda.
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { textos } from '../textos'
import { useAgendaDoDiaVM, type AgendaDoDiaVM } from '../viewmodels/useAgendaDoDiaVM'
import type { Visao } from '../model/periodo'
import {
  useAgendaDoPeriodoVM,
  useVisaoDaAgenda,
  type AgendaDoPeriodoVM,
} from '../viewmodels/useAgendaDoPeriodoVM'
import {
  CabecalhoDoPeriodoNoCelular,
  MesDaAgenda,
  MesNoCelular,
  SemanaDaAgenda,
  SemanaNoCelular,
} from '../views/AgendaDoPeriodo'
import { BotoesFlutuantes } from '../views/BotoesFlutuantes'
import { CabecalhoDaAgenda, SeletorDeVisao } from '../views/CabecalhoDaAgenda'
import { AgendaCarregando, AgendaVazia } from '../views/EstadosDaAgenda'
import { GradeDaAgenda } from '../views/GradeDaAgenda'
import { ListaDoDia } from '../views/ListaDoDia'
import { DetalheConectado } from '../views/Detalhe'
import { useDetalheVM } from '../viewmodels/useDetalheVM'
import { PainelDeNovoConectado } from '../views/NovoAgendamento'
import { useNovoAgendamentoVM, type ParametrosDoNovo } from '../viewmodels/useNovoAgendamentoVM'

interface EstadoDaTela {
  semUnidade: boolean
  escolhaAUnidade: boolean
  carregando: boolean
  erro: boolean
}

/** Sem unidade, escolha da unidade, carregando ou erro. */
function Estados({ vm }: { vm: EstadoDaTela }) {
  if (vm.semUnidade) {
    return <p className="text-sm text-muted-foreground">{textos.semUnidade}</p>
  }
  if (vm.escolhaAUnidade) {
    return <p className="text-sm text-muted-foreground">{textos.escolhaAUnidade}</p>
  }
  if (vm.carregando) return <AgendaCarregando />
  if (vm.erro) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm">{textos.erro}</p>
        <Button variant="outline" onClick={() => window.location.reload()}>
          {textos.tentarDeNovo}
        </Button>
      </div>
    )
  }
  return null
}

function Conteudo({ vm }: { vm: AgendaDoDiaVM }) {
  if (vm.semUnidade || vm.escolhaAUnidade || vm.carregando || vm.erro) return <Estados vm={vm} />
  return (
    <>
      <div className="hidden min-h-0 flex-1 md:flex md:flex-col">
        {vm.vazio && vm.colunas.length === 0 ? (
          <AgendaVazia data={vm.titulo} unidade={vm.nomeDaUnidade} aoCriar={() => vm.abrirNovo()} />
        ) : (
          <GradeDaAgenda
            colunas={vm.colunas}
            inicio={vm.inicio}
            fim={vm.fim}
            agora={vm.agora}
            aoAbrir={vm.abrir}
          />
        )}
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto md:hidden">
        <ListaDoDia
          data={vm.titulo}
          resumo={vm.resumoDoBarbeiro || vm.resumo}
          barbeiros={vm.barbeiros}
          barbeiroSelecionado={vm.barbeiroSelecionado}
          aoEscolherBarbeiro={vm.escolherBarbeiro}
          itens={vm.itensDaLista}
          aoDiaAnterior={vm.diaAnterior}
          aoProximoDia={vm.proximoDia}
          aoAbrir={vm.abrir}
          aoAgendar={vm.agendarNoLivre}
          aoNovo={() => vm.abrirNovo()}
          aoEncaixe={() => vm.abrirNovo({ encaixe: true })}
        />
      </div>
    </>
  )
}

export function PaginaDaAgenda() {
  const { visao, mudarVisao } = useVisaoDaAgenda()
  const { id } = useParams()
  const idDoDetalhe = id && /^\d+$/.test(id) ? Number(id) : null
  return (
    <div className="flex min-h-0 flex-1 flex-col gap-6">
      <SeletorDeVisao visao={visao} aoMudar={mudarVisao} className="flex md:hidden" />
      {visao === 'dia' ? (
        <AgendaDoDia aoMudarVisao={mudarVisao} />
      ) : (
        <AgendaDoPeriodo key={visao} visao={visao} aoMudarVisao={mudarVisao} />
      )}
      {idDoDetalhe != null && <DetalheDaRota key={idDoDetalhe} id={idDoDetalhe} />}
    </div>
  )
}

function AgendaDoDia({ aoMudarVisao }: { aoMudarVisao: (visao: Visao) => void }) {
  const vm = useAgendaDoDiaVM()
  return (
    <>
      <div className="hidden md:block">
        <CabecalhoDaAgenda
          visao="dia"
          aoMudarVisao={aoMudarVisao}
          titulo={vm.titulo}
          resumo={vm.resumo}
          unidade={vm.nomeDaUnidade}
          ehHoje={vm.ehHoje}
          aoAnterior={vm.diaAnterior}
          aoProximo={vm.proximoDia}
          aoHoje={vm.irParaHoje}
          aoEncaixe={() => vm.abrirNovo({ encaixe: true })}
          aoNovo={() => vm.abrirNovo()}
        />
      </div>
      <Conteudo vm={vm} />
      {vm.novo && vm.unidadeId != null && (
        <NovoConectado
          unidadeId={vm.unidadeId}
          unidadeNome={vm.nomeDaUnidade}
          dataInicial={vm.data}
          encaixe={vm.novo.encaixe}
          barbeiroId={vm.novo.barbeiroId}
          hora={vm.novo.hora}
          aoCriar={vm.fecharNovo}
          aoFechar={vm.fecharNovo}
        />
      )}
    </>
  )
}

function AgendaDoPeriodo({
  visao,
  aoMudarVisao,
}: {
  visao: Exclude<Visao, 'dia'>
  aoMudarVisao: (visao: Visao) => void
}) {
  const vm = useAgendaDoPeriodoVM(visao)
  return (
    <>
      <div className="hidden md:block">
        <CabecalhoDaAgenda
          visao={visao}
          aoMudarVisao={aoMudarVisao}
          titulo={vm.titulo}
          resumo={vm.resumo}
          unidade={vm.nomeDaUnidade}
          ehHoje={vm.contemHoje}
          aoAnterior={vm.anterior}
          aoProximo={vm.proximo}
          aoHoje={vm.irParaHoje}
          aoEncaixe={() => vm.abrirNovo({ encaixe: true })}
          aoNovo={() => vm.abrirNovo()}
        />
      </div>
      <ConteudoDoPeriodo vm={vm} />
      {vm.novo && vm.unidadeId != null && (
        <NovoConectado
          unidadeId={vm.unidadeId}
          unidadeNome={vm.nomeDaUnidade}
          dataInicial={vm.dataDoNovo}
          encaixe={vm.novo.encaixe}
          aoCriar={vm.fecharNovo}
          aoFechar={vm.fecharNovo}
        />
      )}
    </>
  )
}

function ConteudoDoPeriodo({ vm }: { vm: AgendaDoPeriodoVM }) {
  if (vm.semUnidade || vm.escolhaAUnidade || vm.carregando || vm.erro) return <Estados vm={vm} />
  return (
    <>
      <div className="hidden min-h-0 flex-1 overflow-y-auto md:block">
        {vm.visao === 'semana' ? <SemanaDaAgenda vm={vm} /> : <MesDaAgenda vm={vm} />}
      </div>
      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto pb-20 md:hidden">
        <CabecalhoDoPeriodoNoCelular vm={vm} />
        {vm.visao === 'semana' ? <SemanaNoCelular vm={vm} /> : <MesNoCelular vm={vm} />}
        <BotoesFlutuantes
          aoEncaixe={() => vm.abrirNovo({ encaixe: true })}
          aoNovo={() => vm.abrirNovo()}
        />
      </div>
    </>
  )
}

function NovoConectado(p: ParametrosDoNovo & { aoFechar: () => void }) {
  const vm = useNovoAgendamentoVM(p)
  return <PainelDeNovoConectado vm={vm} aoFechar={p.aoFechar} />
}

function DetalheDaRota({ id }: { id: number }) {
  const navegar = useNavigate()
  const [parametros] = useSearchParams()
  const vm = useDetalheVM(id, () => navegar({ pathname: '/agenda', search: parametros.toString() }))
  return <DetalheConectado vm={vm} />
}
