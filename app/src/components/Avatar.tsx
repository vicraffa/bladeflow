import { Text, View } from 'react-native'

interface AvatarProps {
  /** Iniciais do nome; sem iniciais, mostra o símbolo de "qualquer um". */
  iniciais: string | null
  selecionado?: boolean
}

/**
 * Círculo com as iniciais. A foto do barbeiro entra aqui quando a API tiver fotos (P42: o
 * armazenamento ainda vai ser decidido num ADR).
 */
export function Avatar({ iniciais, selecionado = false }: AvatarProps) {
  return (
    <View
      className={`h-16 w-16 items-center justify-center rounded-full ${
        selecionado ? 'bg-primary' : 'bg-muted'
      }`}
    >
      <Text
        className={`text-lg font-semibold ${selecionado ? 'text-primary-foreground' : 'text-foreground'}`}
      >
        {iniciais ?? '⇄'}
      </Text>
    </View>
  )
}
