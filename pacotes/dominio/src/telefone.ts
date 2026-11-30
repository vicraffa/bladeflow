// Telefone chega da API em E.164 (`+5511987654321`) e é mostrado no formato brasileiro.

const BRASIL = /^\+55(\d{2})(\d{4,5})(\d{4})$/

/**
 * `"+5511987654321"` → `(11) 98765-4321`; `"+551133334444"` → `(11) 3333-4444`.
 * O que não for um número do Brasil em E.164 volta como veio.
 */
export function formatarTelefone(e164: string): string {
  const partes = BRASIL.exec(e164.trim())
  if (!partes) return e164
  const [, ddd, prefixo, final] = partes
  return `(${ddd}) ${prefixo}-${final}`
}
