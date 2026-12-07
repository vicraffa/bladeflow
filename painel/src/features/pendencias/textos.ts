export const textos = {
  titulo: 'Pendências',
  abas: {
    semPagamento: 'Sem pagamento',
    naoAtualizado: 'Não atualizado',
    semBarbeiro: 'Sem barbeiro',
  },
  explicacao: {
    semPagamento:
      'Atendimentos já começados ou concluídos, com valor devido e sem pagamento válido.',
    naoAtualizado:
      'Atendimentos que passaram do horário sem ninguém marcar o que aconteceu. Corrija o status.',
    semBarbeiro:
      'Agendamentos que ficaram sem barbeiro numa mudança de jornada, bloqueio ou unidade.',
  },
  colunas: {
    naoAtualizado: ['Horário', 'Cliente', 'Barbeiro · unidade', 'Situação', 'Crédito / valor'],
    semBarbeiro: ['Horário', 'Cliente', 'Origem', 'Serviços', 'Preço gravado'],
  },
  acoes: { corrigir: 'Corrigir status', atribuir: 'Atribuir barbeiro' },
  vazio: {
    'sem-pagamento': 'Nenhum atendimento sem pagamento.',
    'nao-atualizado': 'Nenhum atendimento sem atualização.',
    'sem-barbeiro': 'Nenhum agendamento sem barbeiro.',
  },
  erro: 'Não foi possível carregar as pendências.',
  tentarDeNovo: 'Tentar de novo',
  semBarbeiro: 'Sem barbeiro',
  situacaoNaoAtualizado: 'Não atualizado',
  creditoReservado: 'Crédito reservado',
  pagina: (atual: number, total: number) => `Página ${atual} de ${total}`,
  origem: (anterior: string | null, motivo: string | null) =>
    [anterior ? `Era de ${anterior}` : null, motivo].filter(Boolean).join(': ') ||
    'Sem barbeiro desde a criação.',
  atendimentosNoDia: (n: number) =>
    n === 0 ? 'Livre no horário · nenhum atendimento no dia' : `Livre no horário · ${n} no dia`,
  quemNaoAparece: (lista: string) => `Não aparecem: ${lista}.`,
  atribuido: 'Barbeiro atribuído',
  canceladoPelaBarbearia: 'Agendamento cancelado pela barbearia',
}
