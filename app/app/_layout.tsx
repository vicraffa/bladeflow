// Layout raiz: providers e a escolha entre a área de acesso e a do cliente pela sessão.
// Com Stack.Protected, iniciar ou encerrar a sessão troca de área sem navegação manual.
import '../global.css'
import { QueryClientProvider } from '@tanstack/react-query'
import { Stack } from 'expo-router'
import * as SplashScreen from 'expo-splash-screen'
import { StatusBar } from 'expo-status-bar'
import { useEffect, useState } from 'react'
import { SafeAreaProvider } from 'react-native-safe-area-context'
import { criarQueryClient } from '@/lib/queryClient'
import { carregarSessao } from '@/lib/sessao'
import { useEstadoDaSessao } from '@/lib/useSessao'

void SplashScreen.preventAutoHideAsync()

export default function LayoutRaiz() {
  const [cliente] = useState(criarQueryClient)
  const estado = useEstadoDaSessao()

  useEffect(() => {
    void carregarSessao()
  }, [])

  useEffect(() => {
    if (estado !== 'carregando') void SplashScreen.hideAsync()
    // Sem sessão, nada do cliente anterior fica em cache.
    if (estado === 'anonimo') cliente.clear()
  }, [estado, cliente])

  if (estado === 'carregando') return null
  const autenticado = estado === 'autenticado'

  return (
    <SafeAreaProvider>
      <QueryClientProvider client={cliente}>
        <StatusBar style="dark" />
        <Stack screenOptions={{ headerShown: false }}>
          <Stack.Protected guard={autenticado}>
            <Stack.Screen name="(cliente)" />
          </Stack.Protected>
          <Stack.Protected guard={!autenticado}>
            <Stack.Screen name="(auth)" />
          </Stack.Protected>
        </Stack>
      </QueryClientProvider>
    </SafeAreaProvider>
  )
}
