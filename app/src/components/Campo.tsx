import { useState } from 'react'
import { Text, TextInput, View, type TextInputProps } from 'react-native'

export interface CampoProps extends Omit<TextInputProps, 'value' | 'onChangeText' | 'className'> {
  rotulo: string
  valor: string
  aoMudar: (texto: string) => void
  ajuda?: string
  erro?: string
}

/** Campo de texto com rótulo, ajuda e erro (borda de 2 px no foco e em vermelho no erro). */
export function Campo({ rotulo, valor, aoMudar, ajuda, erro, onBlur, ...resto }: CampoProps) {
  const [emFoco, setEmFoco] = useState(false)
  const borda = erro
    ? 'border-2 border-destructive'
    : emFoco
      ? 'border-2 border-ring'
      : 'border border-input'
  return (
    <View className="gap-1.5">
      <Text className="text-sm font-medium text-foreground">{rotulo}</Text>
      <TextInput
        accessibilityLabel={rotulo}
        accessibilityHint={erro ?? ajuda}
        value={valor}
        onChangeText={aoMudar}
        onFocus={() => setEmFoco(true)}
        onBlur={(evento) => {
          setEmFoco(false)
          onBlur?.(evento)
        }}
        placeholderTextColor="#71717a"
        className={`h-11 rounded-md bg-background px-3 text-base text-foreground ${borda}`}
        {...resto}
      />
      {erro ? (
        <Text className="text-xs text-destructive">{erro}</Text>
      ) : ajuda ? (
        <Text className="text-xs text-muted-foreground">{ajuda}</Text>
      ) : null}
    </View>
  )
}
