// Diálogo de corrigir status (a partir de NAO_ATUALIZADO, P35), usado no detalhe da agenda e nas Pendências.
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Label } from '@/components/ui/label'
import { cn } from '@/lib/utils'

export interface OpcaoDeCorrecao {
  id: string
  titulo: string
  efeito: string
}

export function DialogoDeCorrigirStatus({
  aberto,
  aoMudarAbertura,
  subtitulo,
  opcoes,
  selecionada,
  aoEscolher,
  salvando,
  aoSalvar,
  podeDevolverMesmoAssim,
  devolverMesmoAssim,
  aoDevolverMesmoAssim,
}: {
  aberto: boolean
  aoMudarAbertura: (aberto: boolean) => void
  subtitulo: string
  opcoes: OpcaoDeCorrecao[]
  selecionada: string
  aoEscolher?: (id: string) => void
  salvando?: boolean
  /** Cancelado pelo cliente fora do prazo, com crédito: só o ADMIN (P35). */
  podeDevolverMesmoAssim?: boolean
  devolverMesmoAssim?: boolean
  aoDevolverMesmoAssim?: (devolver: boolean) => void
  aoSalvar?: () => void
}) {
  return (
    <Dialog open={aberto} onOpenChange={aoMudarAbertura}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Corrigir status</DialogTitle>
          <DialogDescription>{subtitulo}</DialogDescription>
        </DialogHeader>
        <div role="radiogroup" aria-label="Novo status" className="flex flex-col gap-2">
          {opcoes.map((o) => (
            <button
              key={o.id}
              type="button"
              role="radio"
              aria-checked={o.id === selecionada}
              onClick={() => aoEscolher?.(o.id)}
              className={cn(
                'flex cursor-pointer flex-col gap-1 rounded-md p-4 text-left focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none',
                o.id === selecionada
                  ? 'border-2 border-primary bg-primary-subtle'
                  : 'border border-border',
              )}
            >
              <span className="text-sm font-medium">{o.titulo}</span>
              <span className="text-xs text-muted-foreground">{o.efeito}</span>
            </button>
          ))}
        </div>
        {podeDevolverMesmoAssim && (
          <div className="flex items-center gap-2">
            <Checkbox
              id="corrigir-devolver-mesmo-assim"
              checked={devolverMesmoAssim}
              onCheckedChange={(v) => aoDevolverMesmoAssim?.(v === true)}
            />
            <Label htmlFor="corrigir-devolver-mesmo-assim" className="font-normal">
              Devolver o crédito mesmo assim
            </Label>
          </div>
        )}
        <Aviso>A correção fica no histórico, em nome de quem fez.</Aviso>
        <DialogFooter>
          <Button variant="outline" onClick={() => aoMudarAbertura(false)}>
            Cancelar
          </Button>
          <Button disabled={!selecionada || salvando} onClick={aoSalvar}>
            Salvar correção
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
