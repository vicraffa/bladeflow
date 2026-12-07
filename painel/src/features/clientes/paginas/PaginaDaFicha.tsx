// Ficha do cliente (`/clientes/:id`) ligada aos ViewModels. O ADMIN contrata, renova, cancela,
// desfaz e corrige o pagamento do ciclo pela ficha (painel-v1.md, rodada 3).
import { useParams } from 'react-router'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { textos as textosDaAssinatura } from '@/features/assinaturas/textos'
import {
  acoesPossiveis,
  useAcoesDaAssinatura,
  type AcoesDaAssinaturaVM,
} from '@/features/assinaturas/viewmodels/useAcoesDaAssinatura'
import { AcoesDaLinha } from '@/features/assinaturas/views/Assinaturas'
import { DialogosDaAssinatura } from '@/features/assinaturas/views/Dialogos'
import type { FichaDoCliente } from '../model/clientes'
import { textos } from '../textos'
import { useDadosDoClienteVM, useFichaVM, type FichaVM } from '../viewmodels/useFichaVM'
import {
  BlocoDaAssinatura,
  BlocoDosAtendimentos,
  BlocoDosCiclos,
  BlocoDosDados,
  CabecalhoDaFicha,
  VoltarParaClientes,
} from '../views/Ficha'

function Dados({ ficha }: { ficha: FichaDoCliente }) {
  return <BlocoDosDados vm={useDadosDoClienteVM(ficha)} />
}

/** Em vigor: renovar, cancelar, desfazer. Expirada: renovar (começa hoje) ou contratar outra.
 * Cancelada ou nenhuma: contratar. */
function AcoesDaFicha({
  vm,
  acoes,
  clienteId,
  nome,
}: {
  vm: FichaVM['assinatura']
  acoes: AcoesDaAssinaturaVM
  clienteId: number
  nome: string
}) {
  const a = vm.dados
  const contratar = (
    <Button variant="secondary" onClick={() => acoes.abrirContratacao(clienteId, nome)}>
      {textosDaAssinatura.acoes.contratar}
    </Button>
  )
  if (!a || a.status === 'CANCELADA') return <div className="flex">{contratar}</div>
  const ultimo = vm.ultimoCiclo
  const podem = acoesPossiveis(a)
  return (
    <div className="flex flex-wrap gap-2">
      <AcoesDaLinha
        l={{ id: String(a.id), ...podem, renovar: podem.renovar && ultimo != null }}
        aoRenovar={() => ultimo && acoes.abrirRenovacao(a, ultimo)}
        aoCancelar={() => acoes.abrirCancelamento(a)}
        aoDesfazer={() => void acoes.desfazer(a.id ?? 0)}
        desfazendo={acoes.desfazendo}
      />
      {a.status === 'EXPIRADA' && contratar}
      {podem.motivoSemRenovar && (
        <p className="w-full text-xs text-muted-foreground">{podem.motivoSemRenovar}</p>
      )}
    </div>
  )
}

export function PaginaDaFicha() {
  const { id } = useParams()
  const vm = useFichaVM(Number(id))
  const acoes = useAcoesDaAssinatura()
  return (
    <div className="flex flex-col gap-4">
      <VoltarParaClientes />
      {vm.carregando ? (
        <div className="flex flex-col gap-3" aria-busy="true">
          <Skeleton className="h-8 w-72 max-w-full" />
          <Skeleton className="h-40" />
        </div>
      ) : vm.naoEncontrado ? (
        <p className="text-sm text-muted-foreground">{textos.ficha.naoEncontrado}</p>
      ) : vm.erro || !vm.ficha || !vm.cabecalho ? (
        <div className="flex flex-col items-start gap-3">
          <p className="text-sm text-muted-foreground">{textos.ficha.erro}</p>
          <Button variant="outline" onClick={vm.tentarDeNovo}>
            {textos.tentarDeNovo}
          </Button>
        </div>
      ) : (
        <>
          <CabecalhoDaFicha {...vm.cabecalho} />
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            <BlocoDaAssinatura
              a={vm.assinatura}
              acoes={
                acoes.ehAdmin ? (
                  <AcoesDaFicha
                    vm={vm.assinatura}
                    acoes={acoes}
                    clienteId={vm.ficha.id ?? 0}
                    nome={vm.cabecalho.nome}
                  />
                ) : undefined
              }
            />
            <Dados
              key={`${vm.ficha.id}-${vm.ficha.nome}-${vm.ficha.observacoes ?? ''}`}
              ficha={vm.ficha}
            />
          </div>
          <BlocoDosAtendimentos h={vm.atendimentos} />
          <BlocoDosCiclos
            c={vm.ciclos}
            aoCorrigir={
              acoes.ehAdmin
                ? (cicloId) => {
                    const linha = vm.ciclos.linhas.find((l) => l.id === cicloId)
                    if (linha) acoes.abrirCorrecao(linha.ciclo)
                  }
                : undefined
            }
          />
        </>
      )}
      <DialogosDaAssinatura acoes={acoes} />
    </div>
  )
}
