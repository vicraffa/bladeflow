import { Text, View } from 'react-native'

interface AvisoProps {
  texto: string
  tipo?: 'erro' | 'info' | 'sucesso'
}

const estilos = {
  erro: { caixa: 'border-destructive bg-background', texto: 'text-destructive' },
  info: { caixa: 'border-border bg-muted', texto: 'text-muted-foreground' },
  sucesso: { caixa: 'border-sucesso-borda bg-sucesso-bg', texto: 'text-sucesso-texto' },
}

/** Aviso em linha. Erro é anunciado pelo leitor de tela assim que aparece. */
export function Aviso({ texto, tipo = 'info' }: AvisoProps) {
  const estilo = estilos[tipo]
  return (
    <View
      accessibilityRole={tipo === 'erro' ? 'alert' : undefined}
      accessibilityLiveRegion={tipo === 'erro' ? 'assertive' : 'polite'}
      className={`rounded-md border px-3 py-2.5 ${estilo.caixa}`}
    >
      <Text className={`text-sm ${estilo.texto}`}>{texto}</Text>
    </View>
  )
}
