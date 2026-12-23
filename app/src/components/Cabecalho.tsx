import { Text, View } from 'react-native'

interface CabecalhoProps {
  titulo: string
  subtitulo?: string
}

/** Marca e título das telas de acesso. */
export function Cabecalho({ titulo, subtitulo }: CabecalhoProps) {
  return (
    <View className="gap-2 pt-6">
      <View className="mb-4 flex-row items-center gap-2">
        <View className="h-8 w-8 items-center justify-center rounded-md bg-primary">
          <Text className="text-base font-semibold text-primary-foreground">B</Text>
        </View>
        <Text className="text-base font-semibold text-foreground">BladeFlow</Text>
      </View>
      <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
        {titulo}
      </Text>
      {subtitulo ? <Text className="text-sm text-muted-foreground">{subtitulo}</Text> : null}
    </View>
  )
}
