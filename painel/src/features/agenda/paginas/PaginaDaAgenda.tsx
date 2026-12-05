// Agenda do dia (`/agenda` e `/agenda/:id`): grade no desktop, lista de um barbeiro por vez no
// celular; o detalhe abre como painel lateral sobre a agenda.
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { textos } from '../textos'
import { useAgendaDoDiaVM, type AgendaDoDiaVM } from '../viewmodels/useAgendaDoDiaVM'
import { CabecalhoDaAgenda } from '../views/CabecalhoDaAgenda'
import { AgendaCarregando, AgendaVazia } from '../views/EstadosDaAgenda'
import { GradeDaAgenda } from '../views/GradeDaAgenda'
import { ListaDoDia } from '../views/ListaDoDia'
import { DetalheConectado } from '../views/Detalhe'
import { useDetalheVM } from '../viewmodels/useDetalheVM'
import { PainelDeNovoConectado } from '../views/NovoAgendamento'
import { useNovoAgendamentoVM, type ParametrosDoNovo } from '../viewmodels/useNovoAgendamentoVM'

function Conteudo({ vm }: { vm: AgendaDoDiaVM }) {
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
  return (
    <>
      <div className="hidden md:block">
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
      <div className="md:hidden">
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
  const vm = useAgendaDoDiaVM()
  const { id } = useParams()
  const idDoDetalhe = id && /^\d+$/.test(id) ? Number(id) : null
  return (
    <div className="flex flex-col gap-6">
      <div className="hidden md:block">
        <CabecalhoDaAgenda
          titulo={vm.titulo}
          resumo={vm.resumo}
          unidade={vm.nomeDaUnidade}
          ehHoje={vm.ehHoje}
          aoDiaAnterior={vm.diaAnterior}
          aoProximoDia={vm.proximoDia}
          aoHoje={vm.irParaHoje}
          aoEncaixe={() => vm.abrirNovo({ encaixe: true })}
          aoNovo={() => vm.abrirNovo()}
        />
      </div>
      <Conteudo vm={vm} />
      {idDoDetalhe != null && <DetalheDaRota key={idDoDetalhe} id={idDoDetalhe} />}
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
    </div>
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
