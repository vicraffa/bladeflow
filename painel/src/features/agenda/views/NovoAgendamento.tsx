// Novo agendamento e encaixe ligados ao ViewModel: busca e cadastro rápido do cliente, data,
// confirmação do encaixe e avulso no limite do plano. O resto é o PainelDeNovoAgendamento.
import { Search, UserPlus } from 'lucide-react'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { iniciais } from '@/lib/iniciais'
import { textos } from '../textos'
import type { NovoAgendamentoVM } from '../viewmodels/useNovoAgendamentoVM'
import { PainelDeNovoAgendamento } from './Paineis'

const t = textos.formNovo

function SecaoDoCliente({ vm }: { vm: NovoAgendamentoVM }) {
  if (vm.cliente) {
    return (
      <div className="flex items-center gap-3 rounded-md border border-border p-4">
        <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-muted text-sm font-medium">
          {iniciais(vm.cliente.nome)}
        </span>
        <div className="flex min-w-0 flex-1 flex-col gap-0.5">
          <span className="text-sm font-medium">{vm.cliente.nome}</span>
          <span className="text-xs text-muted-foreground">{vm.cliente.detalhe}</span>
        </div>
        <Button variant="link" onClick={vm.trocarCliente}>
          {t.trocarCliente}
        </Button>
      </div>
    )
  }
  if (vm.cadastroAberto) {
    return (
      <form
        className="flex flex-col gap-3 rounded-md border border-border p-4"
        onSubmit={(e) => {
          e.preventDefault()
          void vm.salvarCliente()
        }}
      >
        <Campo id="novo-cliente-nome" rotulo={t.nome}>
          <Input
            value={vm.novoCliente.nome}
            onChange={(e) => vm.setNovoCliente({ ...vm.novoCliente, nome: e.target.value })}
            autoComplete="off"
          />
        </Campo>
        <Campo id="novo-cliente-telefone" rotulo={t.telefone}>
          <Input
            value={vm.novoCliente.telefone}
            onChange={(e) => vm.setNovoCliente({ ...vm.novoCliente, telefone: e.target.value })}
            inputMode="tel"
            autoComplete="off"
          />
        </Campo>
        <div className="flex gap-2">
          <Button type="button" variant="outline" onClick={vm.fecharCadastro}>
            {textos.novoAg.cancelar}
          </Button>
          <Button type="submit" disabled={vm.salvandoCliente}>
            {t.salvarCliente}
          </Button>
        </div>
      </form>
    )
  }
  return (
    <div className="flex flex-col gap-2">
      <Campo id="busca-cliente" rotulo={t.buscar} ajuda={t.buscarAjuda}>
        <Input
          type="search"
          value={vm.busca}
          onChange={(e) => vm.setBusca(e.target.value)}
          autoComplete="off"
        />
      </Campo>
      {vm.resultados.length > 0 && (
        <ul className="flex flex-col rounded-md border border-border" aria-label={t.buscar}>
          {vm.resultados.map((c) => (
            <li key={c.id} className="border-b border-border last:border-0">
              <button
                type="button"
                onClick={c.escolher}
                className="flex w-full cursor-pointer items-center justify-between gap-3 px-3 py-2 text-left text-sm hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
              >
                <span className="font-medium">{c.nome}</span>
                <span className="text-xs text-muted-foreground">{c.telefone}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {vm.nenhumCliente && (
        <p className="flex items-center gap-2 text-xs text-muted-foreground">
          <Search className="size-3.5" aria-hidden />
          {t.nenhumCliente}
        </p>
      )}
      <Button variant="outline" className="self-start" onClick={vm.abrirCadastro}>
        <UserPlus aria-hidden />
        {t.cadastrarCliente}
      </Button>
    </div>
  )
}

function Avisos({ vm }: { vm: NovoAgendamentoVM }) {
  return (
    <>
      {vm.precisaConfirmar && (
        <div className="flex flex-col gap-2">
          <Aviso tipo="atencao">{t.avisoEncaixe}</Aviso>
          <div className="flex items-center gap-2">
            <Checkbox
              id="confirmo-encaixe"
              checked={vm.confirmoEncaixe}
              onCheckedChange={(v) => vm.setConfirmoEncaixe(v === true)}
            />
            <Label htmlFor="confirmo-encaixe" className="font-normal">
              {t.confirmoEncaixe}
            </Label>
          </div>
        </div>
      )}
      {vm.limiteAtingido && (
        <div className="flex flex-col gap-2">
          <Aviso tipo="atencao">{t.limiteAtingido}</Aviso>
          <div className="flex items-center gap-2">
            <Checkbox
              id="agendar-avulso"
              checked={vm.avulso}
              onCheckedChange={(v) => vm.setAvulso(v === true)}
            />
            <Label htmlFor="agendar-avulso" className="font-normal">
              {t.agendarAvulso}
            </Label>
          </div>
        </div>
      )}
    </>
  )
}

export function PainelDeNovoConectado({
  vm,
  aoFechar,
}: {
  vm: NovoAgendamentoVM
  aoFechar: () => void
}) {
  return (
    <PainelDeNovoAgendamento
      aberto
      aoMudarAbertura={(aberto) => (aberto ? undefined : aoFechar())}
      titulo={vm.titulo}
      subtitulo={vm.subtitulo}
      cliente={{ nome: '', detalhe: '' }}
      secaoDoCliente={<SecaoDoCliente vm={vm} />}
      servicos={vm.servicos}
      aoMarcarServico={vm.marcarServico}
      duracaoTotal={vm.duracaoTotal}
      barbeiros={vm.barbeiros}
      barbeiroSelecionado={vm.barbeiroSelecionado}
      aoEscolherBarbeiro={vm.escolherBarbeiro}
      quemFicouDeFora={vm.quemFicouDeFora}
      data={
        <Campo id="data-do-atendimento" rotulo={t.data} className="max-w-48">
          <Input
            type="date"
            value={vm.data}
            min={vm.hoje}
            onChange={(e) => vm.mudarData(e.target.value)}
          />
        </Campo>
      }
      horarios={vm.horarios}
      aoEscolherHorario={vm.escolherHorario}
      ajudaDoHorario={vm.ajudaDoHorario}
      avisos={<Avisos vm={vm} />}
      resumo={vm.resumo}
      podeConfirmar={vm.podeConfirmar}
      passo={vm.passo}
      aoMudarPasso={vm.setPasso}
      passosCompletos={vm.passosCompletos}
      confirmando={vm.confirmando}
      aoConfirmar={() => void vm.confirmar()}
    />
  )
}
