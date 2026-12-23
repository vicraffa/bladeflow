import { Pressable, Text, View } from 'react-native'

interface OpcaoProps {
  titulo: string
  detalhe?: string
  selecionada: boolean
  aoTocar: () => void
  /** `radio` para escolher um; `checkbox` para marcar vários. */
  tipo?: 'radio' | 'checkbox'
}

/** Linha de escolha numa lista (unidade, serviço, barbeiro). */
export function Opcao({ titulo, detalhe, selecionada, aoTocar, tipo = 'radio' }: OpcaoProps) {
  return (
    <Pressable
      accessibilityRole={tipo}
      accessibilityLabel={titulo}
      accessibilityHint={detalhe}
      accessibilityState={{ checked: selecionada }}
      onPress={aoTocar}
      className={`flex-row items-center gap-3 rounded-md border px-4 py-3 ${
        selecionada ? 'border-primary bg-primary-subtle' : 'border-border bg-card'
      }`}
    >
      <View
        className={`h-5 w-5 items-center justify-center border ${
          tipo === 'radio' ? 'rounded-full' : 'rounded-sm'
        } ${selecionada ? 'border-primary bg-primary' : 'border-input'}`}
      >
        {selecionada ? (
          <Text className="text-xs font-semibold text-primary-foreground">✓</Text>
        ) : null}
      </View>
      <View className="flex-1 gap-0.5">
        <Text className="text-base font-medium text-foreground">{titulo}</Text>
        {detalhe ? <Text className="text-sm text-muted-foreground">{detalhe}</Text> : null}
      </View>
    </Pressable>
  )
}
