import { configure } from '@testing-library/react-native'
import { servidor } from '@/testes/servidor'
import { encerrarSessao } from '@/lib/sessao'

// O SecureStore não existe no Jest: um mapa em memória faz o papel dele.
jest.mock('expo-secure-store', () => {
  const guardados = new Map<string, string>()
  return {
    getItemAsync: jest.fn(async (chave: string) => guardados.get(chave) ?? null),
    setItemAsync: jest.fn(async (chave: string, valor: string) => {
      guardados.set(chave, valor)
    }),
    deleteItemAsync: jest.fn(async (chave: string) => {
      guardados.delete(chave)
    }),
  }
})

// O fetch do Node (guardado pelo jest.ambiente.js) no lugar do polyfill do React Native, para o
// MSW interceptar as requisições.
Object.defineProperty(globalThis, 'fetch', {
  configurable: true,
  writable: true,
  value: (globalThis as unknown as { __fetchDoNode: typeof fetch }).__fetchDoNode,
})

// O expo-crypto é nativo: nos testes, o UUID vem do crypto do Node.
jest.mock('expo-crypto', () => ({ randomUUID: () => globalThis.crypto.randomUUID() }))

configure({ asyncUtilTimeout: 3000 })

beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }))
afterEach(async () => {
  servidor.resetHandlers()
  await encerrarSessao()
})
afterAll(() => servidor.close())
