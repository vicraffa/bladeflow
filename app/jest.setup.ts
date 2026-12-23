import { configure } from '@testing-library/react-native'
import type * as QueryClientDoApp from '@/lib/queryClient'
import { servidor } from '@/testes/servidor'
import { encerrarSessao } from '@/lib/sessao'

// As telas são carregadas aqui, fora do tempo limite de cada teste. Senão o primeiro teste de
// cada arquivo paga a transformação do Expo Router e das telas, que no CI passava dos 5 s.
import './app/_layout'
import './app/(auth)/_layout'
import './app/(auth)/entrar'
import './app/(auth)/cadastro'
import './app/(auth)/recuperacao'
import './app/(cliente)/_layout'
import './app/(cliente)/index'
import './app/(cliente)/agendar'
import './app/(cliente)/agendamento/[id]'
import './app/(cliente)/historico'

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

// Nos testes, a nova tentativa depois de uma falha de rede ou 5xx sai na hora, sem a espera
// crescente do TanStack Query. O número de tentativas e o que se repete seguem os do app.
jest.mock('@/lib/queryClient', () => {
  const real = jest.requireActual<typeof QueryClientDoApp>('@/lib/queryClient')
  return {
    criarQueryClient: () => {
      const cliente = real.criarQueryClient()
      const padrao = cliente.getDefaultOptions()
      cliente.setDefaultOptions({ ...padrao, queries: { ...padrao.queries, retryDelay: 0 } })
      return cliente
    },
  }
})

configure({ asyncUtilTimeout: 3000 })

beforeAll(() => servidor.listen({ onUnhandledFrame: 'error' }))
afterEach(async () => {
  servidor.resetHandlers()
  await encerrarSessao()
})
afterAll(() => servidor.close())
