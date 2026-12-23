import { ActivityIndicator, Text, View } from 'react-native'

export function Carregando({ texto }: { texto: string }) {
  return (
    <View className="items-center gap-3 py-8">
      <ActivityIndicator color="#005c9e" />
      <Text className="text-sm text-muted-foreground">{texto}</Text>
    </View>
  )
}
