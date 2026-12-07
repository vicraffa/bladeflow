import type { MapaDeErros } from '@/lib/erros'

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
    alterarDesconto: 'Alterar desconto',
    valorACobrar: 'Valor a cobrar',
    valorACobrarAjuda: 'Sempre igual ao valor devido. Para cobrar menos, aplique um desconto.',
    forma: 'Forma de pagamento (uma só)',
    gorjeta: 'Gorjeta (opcional)',
    gorjetaAjuda: (forma: string) =>
      `Na mesma forma (${forma}). Fica com o barbeiro e não entra no faturamento.`,
    gorjetaInvalida: 'Digite um valor como 5 ou 5,50.',
    totalRecebido: (forma: string) => `Total recebido no ${forma}`,
    detalheDoTotal: (atendimento: string, gorjeta: string | null) =>
      gorjeta ? `Atendimento ${atendimento} + gorjeta ${gorjeta}` : `Atendimento ${atendimento}`,
    cancelar: 'Cancelar',
    registrar: (valor: string, forma: string) => `Registrar ${valor} no ${forma}`,
    registrando: 'Registrando…',
    registrado: 'Pagamento registrado',
    erroAoCarregar: 'Não foi possível carregar o atendimento.',
    tentarDeNovo: 'Tentar de novo',
    nadaACobrar: 'Nada a cobrar: o atendimento não tem valor devido.',
    coberto: 'Coberto pela assinatura',
    avulso: 'Avulso',
  },
  desconto: {
    valor: 'Desconto (R$)',
    valorAjuda: (maximo: string) => `De 0 até ${maximo} (soma dos serviços avulsos).`,
    motivo: 'Motivo do desconto (opcional)',
    motivoAjuda: 'Até 120 caracteres. Não escreva dados pessoais.',
    motivoLongo: (max: number) => `O motivo do desconto vai até ${max} caracteres.`,
    aplicar: 'Aplicar',
    cancelar: 'Cancelar',
    aplicado: 'Desconto aplicado',
    invalido: 'Digite um valor como 10 ou 10,50.',
    acimaDoMaximo: (maximo: string) => `O desconto vai até ${maximo}.`,
    totalSoAdmin: 'Desconto total (que zera o valor) só pelo administrador.',
  },
  registrado: {
    pago: (forma: string, valor: string, gorjeta: string | null) =>
      gorjeta
        ? `Pago no ${forma} · ${valor} + ${gorjeta} de gorjeta`
        : `Pago no ${forma} · ${valor}`,
    quem: (nome: string, quando: string, unidade: string) =>
      [`Registrado por ${nome}`, quando, unidade].filter(Boolean).join(' · '),
    corrigir: 'Corrigir',
    anular: 'Anular',
    anulado: (forma: string, valor: string) => `Anulado: ${forma} · ${valor}`,
    anuladoPor: (nome: string, motivo: string) => `Por ${nome}. Motivo: ${motivo}`,
    correcao: (nome: string, motivo: string) =>
      `Pagamento corrigido por ${nome}. Motivo: ${motivo}`,
    historico: 'Histórico do pagamento',
  },
  corrigir: {
    titulo: 'Corrigir pagamento',
    forma: 'Forma de pagamento',
    gorjeta: 'Gorjeta',
    desconto: 'Desconto (R$)',
    motivoDesconto: 'Motivo do desconto (opcional)',
    motivo: 'Motivo da correção',
    motivoAjuda: 'Obrigatório, de 3 a 200 caracteres. Não escreva dados pessoais.',
    antes: 'Antes',
    depois: 'Depois',
    resumo: (forma: string, valor: string, gorjeta: string) =>
      `${forma} · ${valor} · gorjeta ${gorjeta}`,
    salvar: 'Salvar correção',
    salvando: 'Salvando…',
    cancelar: 'Cancelar',
    corrigido: 'Pagamento corrigido',
    soFormaEGorjeta: 'Pagamento do ciclo da assinatura: só a forma e a gorjeta.',
  },
  anular: {
    titulo: 'Anular pagamento',
    aviso:
      'O pagamento não é apagado: fica no histórico, riscado, e deixa de contar nos totais. Depois, dá para registrar outro.',
    motivo: 'Motivo da anulação',
    motivoAjuda: 'Obrigatório, de 3 a 200 caracteres. Não escreva dados pessoais.',
    confirmar: 'Anular pagamento',
    anulando: 'Anulando…',
    cancelar: 'Voltar',
    anulado: 'Pagamento anulado',
  },
  erros: {
    PAGAMENTO_JA_REGISTRADO: {
      titulo: 'Já há pagamento registrado',
      mensagem: 'Outra pessoa registrou o pagamento. A tela foi atualizada.',
    },
    PAGAMENTO_ANULADO: {
      titulo: 'Pagamento anulado',
      mensagem: 'Esse pagamento já foi anulado. A tela foi atualizada.',
    },
    SEM_VALOR_DEVIDO: {
      titulo: 'Nada a cobrar',
      mensagem: 'O atendimento não tem valor devido.',
    },
    STATUS_SEM_PAGAMENTO: {
      titulo: 'Não aceita pagamento',
      mensagem: 'Atendimento cancelado ou com falta não recebe pagamento.',
    },
    ANTES_DO_INICIO: {
      titulo: 'Ainda não começou',
      mensagem: 'O pagamento é registrado a partir do início do atendimento.',
    },
    ANULACAO_DE_CICLO_INDISPONIVEL: {
      titulo: 'Não dá para anular',
      mensagem: 'O pagamento do ciclo da assinatura só pode ser corrigido.',
    },
    SEM_PERMISSAO: {
      titulo: 'Sem permissão',
      mensagem: 'Desconto total só pelo administrador.',
    },
  } satisfies MapaDeErros,
}
