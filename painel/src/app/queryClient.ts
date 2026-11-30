import { QueryClient } from '@tanstack/react-query'
import { ErroDaApi } from '@/lib/erros'

export function criarQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        // Erro 4xx é resposta da API, não falha de rede: não adianta repetir.
        retry: (tentativas, erro) =>
          !(erro instanceof ErroDaApi && erro.status < 500) && tentativas < 2,
        refetchOnWindowFocus: false,
      },
    },
  })
}
