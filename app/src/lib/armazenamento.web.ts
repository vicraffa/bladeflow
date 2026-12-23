// Na web (só para o build de conferência e as imagens das telas) não há SecureStore: a sessão
// fica só na memória e some ao recarregar. O app de verdade roda no iOS e no Android.
let valor: string | null = null

export async function lerGuardado(): Promise<string | null> {
  return valor
}

export async function guardar(novo: string): Promise<void> {
  valor = novo
}

export async function apagarGuardado(): Promise<void> {
  valor = null
}
