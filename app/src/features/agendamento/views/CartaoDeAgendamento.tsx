import { Pressable, Text } from 'react-native'
import type { cartaoDoAgendamento } from '../viewmodels/formatos'

type Cartao = ReturnType<typeof cartaoDoAgendamento>

/** Um agendamento na lista (início e histórico); tocar abre o detalhe. */
export function CartaoDeAgendamento({ a, aoTocar }: { a: Cartao; aoTocar: () => void }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${a.quando}, ${a.servicos}`}
      accessibilityHint="Abre o agendamento"
      onPress={aoTocar}
      className="gap-1 rounded-lg border border-border bg-card p-4 active:opacity-80"
    >
      <Text className="text-base font-semibold text-foreground">{a.quando}</Text>
      <Text className="text-sm text-foreground">{a.servicos}</Text>
      <Text className="text-sm text-muted-foreground">{a.ondeEComQuem}</Text>
      <Text
        className={`text-xs font-medium ${
          a.aguardando
            ? 'text-atencao-texto'
            : a.encerrado
              ? 'text-muted-foreground'
              : 'text-primary'
        }`}
      >
        {a.status}
      </Text>
    </Pressable>
  )
}
