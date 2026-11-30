export type FormaDePagamento = 'DINHEIRO' | 'PIX' | 'CARTAO'

export const textos = {
  formas: { DINHEIRO: 'Dinheiro', PIX: 'Pix', CARTAO: 'Cartão' } satisfies Record<
    FormaDePagamento,
    string
  >,
  registrar: {
    titulo: 'Registrar pagamento',
    desconto: 'Desconto',
    aplicarDesconto: 'Aplicar desconto',
    valorACobrar: 'Valor a cobrar',
    valorACobrarAjuda: 'Sempre igual ao valor devido. Para cobrar menos, aplique um desconto.',
    forma: 'Forma de pagamento (uma só)',
    gorjeta: 'Gorjeta (opcional)',
    totalRecebido: (forma: string) => `Total recebido no ${forma}`,
    cancelar: 'Cancelar',
    registrar: (valor: string, forma: string) => `Registrar ${valor} no ${forma}`,
  },
}
