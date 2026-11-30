// Dinheiro chega da API como string ("59.90") e só é convertido para exibição.
// Nenhuma conta de dinheiro é feita no front (docs/padroes/frontend.md).

const formato = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

/** `"59.90"` → `R$ 59,90` (com espaço não separável, como o Intl devolve). */
export function formatarDinheiro(valor: string): string {
  const numero = Number(valor)
  if (valor.trim() === '' || !Number.isFinite(numero)) {
    throw new Error('valor em dinheiro inválido')
  }
  return formato.format(numero)
}

const VALOR_DIGITADO = /^\s*(\d{1,8})(?:[.,](\d{1,2}))?\s*$/

/**
 * Texto digitado na tela (`"59,90"`, `"59"`, `"59.9"`) → valor da API (`"59.90"`, `"59.00"`,
 * `"59.90"`). Só manipula texto. Devolve `null` se não for um valor com até 2 casas.
 */
export function paraValorDaApi(digitado: string): string | null {
  const partes = VALOR_DIGITADO.exec(digitado)
  if (!partes) return null
  const inteiro = String(Number(partes[1]))
  const centavos = (partes[2] ?? '').padEnd(2, '0')
  return `${inteiro}.${centavos}`
}

/** Valor da API (`"59.90"`) → texto do campo (`"59,90"`). */
export function paraTextoDeValor(valor: string): string {
  return valor.replace('.', ',')
}
