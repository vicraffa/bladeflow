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

const VALOR_DA_API = /^(\d+)\.(\d{2})$/

/**
 * Valor da API (`"59.90"`) → centavos inteiros (`5990`), exato. Só para exibir somas e avisos
 * antes de enviar (total recebido, desconto total); quem calcula e confere é a API.
 */
export function emCentavos(valor: string): number {
  const partes = VALOR_DA_API.exec(valor.trim())
  if (!partes) throw new Error('valor em dinheiro inválido')
  return Number(partes[1]) * 100 + Number(partes[2])
}

/** Centavos inteiros (`5990`) → valor da API (`"59.90"`). */
export function deCentavos(centavos: number): string {
  if (!Number.isSafeInteger(centavos) || centavos < 0) throw new Error('centavos inválidos')
  return `${Math.trunc(centavos / 100)}.${String(centavos % 100).padStart(2, '0')}`
}

/**
 * Quanto o cliente paga num barbeiro pelos serviços que não são cobertos pela assinatura, somado
 * em centavos. `undefined` se algum desses serviços não tem preço nesse barbeiro. Só para exibir:
 * o valor cobrado é sempre o da API.
 */
export function somaDaParteAvulsa(
  servicoIdsPagos: number[],
  precosDoBarbeiro: { servicoId?: number; preco?: string }[] | undefined,
): string | undefined {
  let centavos = 0
  for (const id of servicoIdsPagos) {
    const preco = precosDoBarbeiro?.find((s) => s.servicoId === id)?.preco
    if (preco == null) return undefined
    centavos += emCentavos(preco)
  }
  return deCentavos(centavos)
}

/** O menor de vários valores da API (`["45.00", "38.50"]` → `"38.50"`); `undefined` sem valores. */
export function menorValor(valores: (string | undefined)[]): string | undefined {
  const presentes = valores.filter((v): v is string => v != null)
  if (presentes.length === 0) return undefined
  return deCentavos(Math.min(...presentes.map(emCentavos)))
}
