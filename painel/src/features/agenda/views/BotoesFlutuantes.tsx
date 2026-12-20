// Botões flutuantes "Encaixe" e "Novo" da agenda no celular (Dia, Semana e Mês). Quem usa deixa
// espaço no fim da tela (`pb-20`) para eles não cobrirem o último item.
import { Plus, Zap } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { textos } from '../textos'

export function BotoesFlutuantes({
  aoEncaixe,
  aoNovo,
}: {
  aoEncaixe?: () => void
  aoNovo?: () => void
}) {
  if (!aoEncaixe && !aoNovo) return null
  return (
    <div className="fixed right-4 bottom-4 flex gap-2">
      {aoEncaixe && (
        <Button
          variant="outline"
          className="h-11 rounded-lg bg-background shadow-flutuante"
          onClick={aoEncaixe}
        >
          <Zap aria-hidden />
          {textos.encaixe}
        </Button>
      )}
      {aoNovo && (
        <Button className="h-11 rounded-lg shadow-flutuante" onClick={aoNovo}>
          <Plus aria-hidden />
          {textos.novo}
        </Button>
      )}
    </div>
  )
}
