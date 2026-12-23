import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { textos } from '../textos'
import type { ConfirmacaoDaAgendaFutura } from '../viewmodels/agendaFutura'

const t = textos.barbeiros

/** Lista dos agendamentos afetados por uma mudança de barbeiro, com confirmação (P12, P36). */
export function DialogoDaPrevia({ vm }: { vm: ConfirmacaoDaAgendaFutura }) {
  return (
    <Dialog open={vm.aberto} onOpenChange={(aberto) => (aberto ? undefined : vm.fechar())}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{vm.titulo}</DialogTitle>
          <DialogDescription>{vm.quantos}</DialogDescription>
        </DialogHeader>
        {vm.mudou && <Aviso tipo="atencao">{t.previa.mudou}</Aviso>}
        <ul
          aria-label={t.previa.listaRotulo}
          className="flex max-h-72 flex-col divide-y divide-border overflow-y-auto rounded-md border border-border"
        >
          {vm.itens.map((i) => (
            <li key={i.id} className="flex flex-col px-3 py-2">
              <span className="text-sm font-medium">
                {i.quando} · {i.cliente}
              </span>
              <span className="text-xs text-muted-foreground">{i.servicos}</span>
            </li>
          ))}
        </ul>
        <Aviso>{t.previa.explicacao}</Aviso>
        <DialogFooter>
          <Button variant="outline" disabled={vm.ocupado} onClick={vm.fechar}>
            {t.previa.voltar}
          </Button>
          <Button variant="destructive" disabled={vm.ocupado} onClick={() => void vm.confirmar()}>
            {vm.rotuloConfirmar}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
