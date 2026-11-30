// Unidade escolhida no seletor, lembrada no aparelho. Guarda só o id (nada pessoal).
const CHAVE = 'bladeflow.unidade'

export function lerUnidadeLembrada(): string | null {
  try {
    return localStorage.getItem(CHAVE)
  } catch {
    return null
  }
}

export function lembrarUnidade(id: string | null) {
  try {
    if (id) localStorage.setItem(CHAVE, id)
    else localStorage.removeItem(CHAVE)
  } catch {
    // sem armazenamento: a unidade fica só na URL
  }
}
