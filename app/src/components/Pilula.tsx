import { Pressable, Text } from 'react-native'

interface PilulaProps {
  rotulo: string
  selecionada: boolean
  aoTocar: () => void
}

/** Botão pequeno de escolha (dia, horário). */
export function Pilula({ rotulo, selecionada, aoTocar }: PilulaProps) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={rotulo}
      accessibilityState={{ selected: selecionada }}
      onPress={aoTocar}
      className={`h-10 items-center justify-center rounded-md border px-3 ${
        selecionada ? 'border-primary bg-primary' : 'border-input bg-background'
      }`}
    >
      <Text
        className={`text-sm font-medium ${selecionada ? 'text-primary-foreground' : 'text-foreground'}`}
      >
        {rotulo}
      </Text>
    </Pressable>
  )
}
