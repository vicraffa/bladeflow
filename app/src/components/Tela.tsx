import type { ReactNode } from 'react'
import { KeyboardAvoidingView, Platform, ScrollView, View } from 'react-native'
import { SafeAreaView } from 'react-native-safe-area-context'

interface TelaProps {
  children: ReactNode
  /** Conteúdo fixo no fim da tela (ex.: o botão principal). */
  rodape?: ReactNode
}

/** Moldura das telas: área segura, teclado e rolagem, com padding de 16 (design.md, celular). */
export function Tela({ children, rodape }: TelaProps) {
  return (
    <SafeAreaView className="flex-1 bg-background">
      <KeyboardAvoidingView
        className="flex-1"
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView contentContainerClassName="grow p-4 gap-6" keyboardShouldPersistTaps="handled">
          {children}
        </ScrollView>
        {rodape ? <View className="border-t border-border p-4">{rodape}</View> : null}
      </KeyboardAvoidingView>
    </SafeAreaView>
  )
}
