import type { Visao } from './model/relatorios'

export const textos = {
  abas: { caixa: 'Caixa', producao: 'Produção', assinaturas: 'Assinaturas' } satisfies Record<
    Visao,
    string
  >,
  periodo: 'Período',
  atalhos: {
    hoje: 'Hoje',
    '7dias': 'Últimos 7 dias',
    mes: 'Este mês',
    'mes-passado': 'Mês passado',
    personalizado: 'Personalizado',
  },
  de: 'De',
  ate: 'Até',
  periodoInvalido: 'O fim vem antes do início.',
  periodoLongo: 'O período pode ter no máximo 366 dias.',
  exportar: 'Exportar CSV',
  erro: 'Não foi possível carregar o relatório.',
  tentarDeNovo: 'Tentar de novo',
  vazio: 'Nada no período.',
  formas: { DINHEIRO: 'Dinheiro', PIX: 'Pix', CARTAO: 'Cartão' } as Record<string, string>,
  caixa: {
    ajuda:
      'O que entrou pela data do pagamento. Gorjeta à parte, fora do total. Pagamentos anulados não contam.',
    total: 'Total recebido',
    atendimentos: 'Atendimentos',
    assinaturas: 'Assinaturas',
    gorjeta: 'Gorjetas',
    pagamentos: (n: number) => `${n} ${n === 1 ? 'pagamento' : 'pagamentos'}`,
    colunas: ['Data', 'Unidade', 'Forma', 'Atendimentos', 'Assinaturas', 'Total', 'Gorjeta'],
  },
  producao: {
    ajuda:
      'Atendimentos concluídos pela data. Assinatura pelo preço do serviço com o barbeiro na reserva; avulso já com o desconto.',
    total: 'Produção',
    avulso: 'Avulso',
    assinatura: 'Assinatura',
    gorjeta: 'Gorjetas',
    atendimentos: (n: number) => `${n} ${n === 1 ? 'atendimento' : 'atendimentos'}`,
    colunas: ['Barbeiro', 'Unidade', 'Atendimentos', 'Avulso', 'Assinatura', 'Total', 'Gorjeta'],
    porDia: 'Por dia',
    colunasDoDia: ['Data', 'Atendimentos', 'Avulso', 'Assinatura', 'Total', 'Gorjeta'],
    semBarbeiro: 'Sem barbeiro',
  },
  assinaturas: {
    ajuda:
      'Em vigor no último dia do período; vendidas e renovadas pelo início do ciclo. Vencendo: próximos 7 dias a partir de hoje.',
    emVigor: 'Em vigor',
    vendidas: 'Vendidas',
    renovadas: 'Renovadas',
    canceladas: 'Canceladas',
    receita: 'Receita dos ciclos',
    porPlano: 'Por plano',
    colunas: ['Plano', 'Em vigor', 'Vendidas', 'Renovadas', 'Canceladas', 'Receita'],
    vencendo: 'Vencendo na semana',
    semVencendo: 'Nenhuma assinatura vence nos próximos 7 dias.',
    colunasVencendo: ['Cliente', 'Plano', 'Último dia'],
    cancelamentoAgendado: 'Cancelamento agendado',
    creditos: 'Uso dos créditos',
    semCreditos: 'Nenhum crédito no período.',
    colunasCreditos: ['Serviço', 'Usados', 'Reservados', 'Dos ciclos em vigor'],
    ilimitado: 'Ilimitado',
  },
}
