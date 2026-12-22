// Pendências (`/pendencias`) ligada ao ViewModel: abas, tabelas e as ações das linhas.
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { DialogoDeCorrigirStatus } from '@/features/agenda'
import { RegistrarPagamento } from '@/features/pagamento'
import { Paginacao } from '@/shared/views/Listas'
import { textos } from '../textos'
import { usePendenciasVM, type PendenciasVM } from '../viewmodels/usePendenciasVM'
import {
  AbasDePendencias,
  PainelDeAtribuirBarbeiro,
  TabelaDePendencias,
  TabelaSemPagamento,
} from '../views/Pendencias'

function Conteudo({ vm }: { vm: PendenciasVM }) {
  if (vm.carregando) {
    return (
      <div className="flex flex-col gap-3" aria-busy="true">
        <Skeleton className="h-5 w-96 max-w-full" />
        <Skeleton className="h-40" />
      </div>
    )
  }
  if (vm.erro) {
    return (
      <div className="flex flex-col items-start gap-3">
        <p className="text-sm text-muted-foreground">{textos.erro}</p>
        <Button variant="outline" onClick={vm.tentarDeNovo}>
          {textos.tentarDeNovo}
        </Button>
      </div>
    )
  }
  if (vm.aba === 'sem-pagamento') {
    const s = vm.semPagamento
    if (s.linhas.length === 0) return <Vazio aba={vm.aba} />
    return (
      <>
        <TabelaSemPagamento
          explicacao={textos.explicacao.semPagamento}
          aReceber={s.aReceber}
          linhas={s.linhas}
          aoRegistrar={s.registrar}
        />
        {s.paginacao.visivel && (
          <Paginacao
            texto={s.paginacao.texto}
            aoAnterior={s.paginacao.anterior}
            aoProxima={s.paginacao.proxima}
          />
        )}
      </>
    )
  }
  if (vm.aba === 'nao-atualizado') {
    const n = vm.naoAtualizado
    if (n.linhas.length === 0) return <Vazio aba={vm.aba} />
    return (
      <>
        <TabelaDePendencias
          explicacao={textos.explicacao.naoAtualizado}
          colunas={textos.colunas.naoAtualizado}
          linhas={n.linhas}
          rotuloDaAcao={textos.acoes.corrigir}
          aoExecutar={n.corrigir}
        />
        {n.paginacao.visivel && (
          <Paginacao
            texto={n.paginacao.texto}
            aoAnterior={n.paginacao.anterior}
            aoProxima={n.paginacao.proxima}
          />
        )}
      </>
    )
  }
  const b = vm.semBarbeiro
  if (b.linhas.length === 0) return <Vazio aba={vm.aba} />
  return (
    <TabelaDePendencias
      explicacao={textos.explicacao.semBarbeiro}
      colunas={textos.colunas.semBarbeiro}
      linhas={b.linhas}
      rotuloDaAcao={textos.acoes.atribuir}
      aoExecutar={b.atribuir}
    />
  )
}

function Vazio({ aba }: { aba: PendenciasVM['aba'] }) {
  return <p className="py-8 text-center text-sm text-muted-foreground">{textos.vazio[aba]}</p>
}

export function PaginaDePendencias() {
  const vm = usePendenciasVM()
  const a = vm.atribuicao
  return (
    <div className="flex flex-col gap-6">
      <AbasDePendencias abas={vm.abas} ativa={vm.aba} aoEscolher={vm.escolherAba} />
      <Conteudo vm={vm} />
      {vm.registrando != null && (
        <RegistrarPagamento
          key={vm.registrando}
          agendamentoId={vm.registrando}
          aoFechar={vm.fecharRegistro}
        />
      )}
      <DialogoDeCorrigirStatus
        aberto={vm.correcao.aberto}
        aoMudarAbertura={(aberto) => (aberto ? undefined : vm.correcao.fechar())}
        subtitulo={vm.correcao.subtitulo}
        opcoes={vm.correcao.opcoes}
        selecionada={vm.correcao.selecionada}
        aoEscolher={vm.correcao.escolher}
        salvando={vm.correcao.salvando}
        aoSalvar={() => void vm.correcao.salvar()}
        podeDevolverMesmoAssim={vm.correcao.podeDevolverMesmoAssim}
        devolverMesmoAssim={vm.correcao.devolverMesmoAssim}
        aoDevolverMesmoAssim={vm.correcao.setDevolverMesmoAssim}
      />
      <PainelDeAtribuirBarbeiro
        aberto={a.aberto}
        aoMudarAbertura={(aberto) => (aberto ? undefined : a.fechar())}
        subtitulo={a.subtitulo}
        motivo={a.motivo}
        barbeirosLivres={a.barbeirosLivres}
        quemNaoAparece={a.quemNaoAparece}
        selecionado={a.selecionado}
        aoEscolher={a.escolher}
        aoAtribuir={() => void a.atribuir()}
        aoCancelarPelaBarbearia={() => void a.cancelarPelaBarbearia()}
        salvando={a.salvando}
        carregando={a.carregando}
        confirmaCancelamento={a.confirmaCancelamento}
        erro={a.erro}
        aoTentarDeNovo={a.tentarDeNovo}
      />
    </div>
  )
}
