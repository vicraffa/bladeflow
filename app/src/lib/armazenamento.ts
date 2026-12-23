// Tokens da sessão só no SecureStore (docs/padroes/frontend.md), nunca no AsyncStorage.
import * as SecureStore from 'expo-secure-store'

const CHAVE = 'bladeflow.sessao'

export async function lerGuardado(): Promise<string | null> {
  return SecureStore.getItemAsync(CHAVE)
}

export async function guardar(valor: string): Promise<void> {
  await SecureStore.setItemAsync(CHAVE, valor)
}

export async function apagarGuardado(): Promise<void> {
  await SecureStore.deleteItemAsync(CHAVE)
}
