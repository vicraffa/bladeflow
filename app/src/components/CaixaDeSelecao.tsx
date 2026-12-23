import { Pressable, Text, View } from 'react-native'

interface CaixaDeSelecaoProps {
  rotulo: string
  marcada: boolean
  aoMudar: (marcada: boolean) => void
  erro?: string
}

export function CaixaDeSelecao({ rotulo, marcada, aoMudar, erro }: CaixaDeSelecaoProps) {
  return (
    <View className="gap-1.5">
      <Pressable
        accessibilityRole="checkbox"
        accessibilityLabel={rotulo}
        accessibilityState={{ checked: marcada }}
        onPress={() => aoMudar(!marcada)}
        className="flex-row items-start gap-3"
      >
        <View
          className={`mt-0.5 h-5 w-5 items-center justify-center rounded-sm border ${
            marcada ? 'border-primary bg-primary' : erro ? 'border-destructive' : 'border-input'
          }`}
        >
          {marcada ? (
            <Text className="text-xs font-semibold text-primary-foreground">✓</Text>
          ) : null}
        </View>
        <Text className="flex-1 text-sm text-foreground">{rotulo}</Text>
      </Pressable>
      {erro ? <Text className="text-xs text-destructive">{erro}</Text> : null}
    </View>
  )
}
