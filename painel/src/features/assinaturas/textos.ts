import type { MapaDeErros } from '@/lib/erros'

export const textos = {
  titulo: 'Assinaturas',
  abas: { ATIVAS: 'Ativas', VENCENDO: 'Vencendo na semana' },
  explicacao: {
    ATIVAS: 'Assinaturas em vigor, com o ciclo atual e o que já está pago.',
    VENCENDO: 'Último dia válido nos próximos 7 dias e sem renovação paga.',
  },
  colunas: ['Cliente', 'Plano', 'Ciclo atual', 'Situação'],
  vazio: {
    ATIVAS: 'Nenhuma assinatura ativa.',
    VENCENDO: 'Nenhuma assinatura vencendo nesta semana.',
  },
  soLeitura: 'Só o administrador contrata, renova e cancela.',
  erro: 'Não foi possível carregar as assinaturas.',
  tentarDeNovo: 'Tentar de novo',
  situacao: (situacao: string | undefined, cicloFuturo: number | null) => {
    switch (situacao) {
      case 'VENCE_HOJE':
        return 'Vence hoje'
      case 'VENCE_AMANHA':
        return 'Vence amanhã'
      case 'RENOVADA':
        return cicloFuturo ? `Renovada · ciclo ${cicloFuturo} pago` : 'Renovada'
      case 'CANCELAMENTO_AGENDADO':
        return 'Cancelamento agendado'
      case 'EXPIRADA':
        return 'Expirada'
      case 'CANCELADA':
        return 'Cancelada'
      default:
        return 'A vencer'
    }
  },
  ciclo: (n: number, de: string, ate: string) => `Ciclo ${n} · ${de} a ${ate}`,
  acoes: {
    contratar: 'Contratar assinatura',
    renovar: 'Renovar',
    cancelar: 'Cancelar',
    desfazer: 'Desfazer cancelamento',
    corrigir: 'Corrigir',
    acoesDe: (nome: string) => `Ações da assinatura de ${nome}`,
  },
  renovarIndisponivel: {
    cicloFuturo: 'Já há um ciclo futuro pago.',
    cancelamento: 'Desfaça o cancelamento para renovar.',
    cancelada: 'Assinatura cancelada não renova. Contrate uma nova.',
  },
  contratar: {
    titulo: 'Contratar assinatura',
    plano: 'Plano',
    semPlanos: 'Nenhum plano ativo. Cadastre um plano em Planos.',
    unidade: 'Unidade do pagamento',
    forma: 'Forma de pagamento',
    detalhePlano: (meses: number, maxFuturos: number) =>
      `${meses === 1 ? '1 mês' : `${meses} meses`} por ciclo · até ${maxFuturos} agendamento${maxFuturos === 1 ? '' : 's'} futuro${maxFuturos === 1 ? '' : 's'}`,
    comeca: 'O primeiro ciclo começa hoje. O pagamento do ciclo é registrado junto.',
    confirmar: (valor: string, forma: string) => `Contratar e receber ${valor} no ${forma}`,
    contratando: 'Contratando…',
    contratada: 'Assinatura contratada',
    cancelar: 'Cancelar',
  },
  renovar: {
    titulo: 'Renovar assinatura',
    resumo: (plano: string, n: number) => `${plano} · ciclo ${n}`,
    antecipada: (inicio: string) => `O novo ciclo começa em ${inicio}, no fim do ciclo atual.`,
    vencida: 'A assinatura venceu: o novo ciclo começa hoje e a data base passa a ser hoje.',
    preco: 'Preço atual do plano',
    confirmar: (valor: string, forma: string) => `Renovar e receber ${valor} no ${forma}`,
    renovando: 'Renovando…',
    renovada: 'Assinatura renovada',
  },
  cancelar: {
    titulo: 'Cancelar assinatura',
    efeito: (ate: string) =>
      `A assinatura continua valendo até ${ate}. Depois disso, termina, sem reembolso. Até lá, dá para desfazer.`,
    confirmar: 'Cancelar no fim do ciclo',
    cancelando: 'Cancelando…',
    voltar: 'Voltar',
    agendado: 'Cancelamento agendado',
    desfeito: 'Cancelamento desfeito',
  },
  corrigirCiclo: (n: number) => `Pagamento do ciclo ${n}`,
  erros: {
    ASSINATURA_ATIVA_EXISTENTE: {
      titulo: 'Já há assinatura ativa',
      mensagem: 'O cliente já tem uma assinatura em vigor. A tela foi atualizada.',
    },
    PLANO_INDISPONIVEL: {
      titulo: 'Plano indisponível',
      mensagem: 'O plano foi inativado. Escolha outro.',
    },
    CICLO_DIVERGENTE: {
      titulo: 'A assinatura mudou',
      mensagem: 'Outra pessoa renovou antes. A tela foi atualizada; confira.',
    },
    CANCELAMENTO_AGENDADO: {
      titulo: 'Cancelamento agendado',
      mensagem: 'Desfaça o cancelamento para renovar.',
    },
    STATUS_INVALIDO: {
      titulo: 'A assinatura não está mais ativa',
      mensagem: 'A tela foi atualizada.',
    },
    CHAVE_IDEMPOTENCIA_REUTILIZADA: {
      titulo: 'Pedido repetido com outros dados',
      mensagem: 'Feche e abra o diálogo de novo.',
    },
    SEM_PERMISSAO: {
      titulo: 'Sem permissão',
      mensagem: 'Só o administrador altera assinaturas.',
    },
  } satisfies MapaDeErros,
}
