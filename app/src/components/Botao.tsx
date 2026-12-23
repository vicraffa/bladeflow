import { ActivityIndicator, Pressable, Text } from 'react-native'

interface BotaoProps {
  rotulo: string
  aoTocar: () => void
  variante?: 'principal' | 'secundario' | 'link'
  /** Desabilita e mostra o indicador (mutação pendente). */
  carregando?: boolean
  rotuloCarregando?: string
  desabilitado?: boolean
}

const fundo = {
  principal: 'h-11 bg-primary',
  secundario: 'h-11 bg-secondary',
  link: 'h-10',
}
const texto = {
  principal: 'text-primary-foreground',
  secundario: 'text-secondary-foreground',
  link: 'text-primary',
}

export function Botao({
  rotulo,
  aoTocar,
  variante = 'principal',
  carregando = false,
  rotuloCarregando,
  desabilitado = false,
}: BotaoProps) {
  const inativo = carregando || desabilitado
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled: inativo, busy: carregando }}
      disabled={inativo}
      onPress={aoTocar}
      className={`flex-row items-center justify-center gap-2 rounded-md px-4 ${fundo[variante]} ${inativo ? 'opacity-60' : ''}`}
    >
      {carregando && variante === 'principal' ? (
        <ActivityIndicator size="small" color="#ffffff" />
      ) : null}
      <Text className={`text-sm font-medium ${texto[variante]}`}>
        {carregando && rotuloCarregando ? rotuloCarregando : rotulo}
      </Text>
    </Pressable>
  )
}
