import { Text, View } from 'react-native'

/** Um dado com o rótulo em cima (resumo e detalhe do agendamento). */
export function Linha({ rotulo, valor }: { rotulo: string; valor: string }) {
  return (
    <View className="gap-0.5">
      <Text className="text-xs font-medium text-muted-foreground">{rotulo}</Text>
      <Text className="text-base text-foreground">{valor}</Text>
    </View>
  )
}
