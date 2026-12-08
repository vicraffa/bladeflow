// Planos (`/planos`, só ADMIN) ligada aos ViewModels. O painel monta depois dos serviços
// carregados, para o formulário começar com a lista completa.
import { useServicos } from '@/features/cadastros/model/cadastros'
import { useEdicaoDePlanoVM, usePlanosVM, type PlanosVM } from '../viewmodels/planos'
import { ListaDePlanos, PainelDePlano } from '../views/Planos'

function PainelConectado({
  lista,
  servicos,
}: {
  lista: PlanosVM
  servicos: { id: number; nome: string; ativo: boolean }[]
}) {
  const vm = useEdicaoDePlanoVM(lista.planoEmEdicao, servicos, lista.fechar)
  return (
    <PainelDePlano
      aberto={lista.painelAberto}
      aoMudarAbertura={(aberto) => (aberto ? undefined : lista.fechar())}
      vm={vm}
    />
  )
}

export function PaginaDePlanos() {
  const lista = usePlanosVM()
  const servicos = useServicos(true)
  const opcoes = (servicos.data ?? []).map((s) => ({
    id: s.id ?? 0,
    nome: s.nome ?? '',
    ativo: s.ativo ?? true,
  }))
  return (
    <div className="flex flex-col gap-4">
      <ListaDePlanos vm={lista} />
      {servicos.data && (
        <PainelConectado
          key={lista.painelAberto ? `aberto-${lista.planoEmEdicao?.id ?? 'novo'}` : 'fechado'}
          lista={lista}
          servicos={opcoes}
        />
      )}
    </div>
  )
}
