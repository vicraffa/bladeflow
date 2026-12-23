import type { MapaDeErros } from '@bladeflow/api-client'

export const textos = {
  inicio: {
    saudacao: (nome: string) => `Olá, ${nome}`,
    agendar: 'Agendar horário',
    proximos: 'Próximos agendamentos',
    nenhum: 'Você não tem agendamentos marcados.',
    carregando: 'Carregando os seus agendamentos…',
    erro: 'Não foi possível carregar os seus agendamentos.',
    tentarDeNovo: 'Tentar de novo',
    sair: 'Sair',
    saindo: 'Saindo…',
    status: {
      AGENDADO: 'Agendado',
      NAO_ATUALIZADO: 'Aguardando confirmação da barbearia',
      CONCLUIDO: 'Concluído',
      CANCELADO: 'Cancelado',
      NAO_COMPARECEU: 'Não compareceu',
    } as Record<string, string>,
    semBarbeiro: 'Barbeiro a definir pela barbearia',
    historico: 'Ver agendamentos anteriores',
  },
  detalhe: {
    voltar: 'Voltar',
    titulo: 'Seu agendamento',
    carregando: 'Carregando o agendamento…',
    erro: 'Não foi possível carregar o agendamento.',
    naoEncontrado: 'Este agendamento não foi encontrado.',
    tentarDeNovo: 'Tentar de novo',
    status: 'Situação',
    valorDoAtendimento: 'Valor do atendimento',
    canceladoPorVoce: (quando: string) => `Cancelado por você ${quando}`,
    canceladoPelaBarbearia: (quando: string) => `Cancelado pela barbearia ${quando}`,
    cancelar: 'Cancelar agendamento',
    prazo: {
      dentro: (ate: string) =>
        `Cancelando até ${ate}, o crédito da assinatura volta para você. Depois disso, o crédito não volta.`,
      ateOInicio: 'Cancelando antes do início do horário, o crédito da assinatura volta para você.',
      fora: (ate: string) =>
        `O prazo para o crédito da assinatura voltar acabou ${ate}. Se cancelar agora, o crédito não volta.`,
      semUnidade:
        'Dentro do prazo da unidade, o crédito da assinatura volta para você. Depois dele, não volta.',
    },
    confirmacao: {
      titulo: 'Cancelar este agendamento?',
      sim: 'Sim, cancelar',
      cancelando: 'Cancelando…',
      nao: 'Não, manter',
      semRemarcacao: 'Não dá para remarcar: para outro horário, faça um novo agendamento.',
    },
    cancelado: {
      titulo: 'Agendamento cancelado',
      devolveu: 'O crédito da assinatura voltou para você.',
      naoDevolveu:
        'O crédito da assinatura não voltou, porque o cancelamento foi depois do prazo da unidade.',
    },
    jaComecou: 'Depois do início do horário, só a barbearia pode cancelar.',
  },
  historico: {
    titulo: 'Agendamentos anteriores',
    voltar: 'Voltar',
    carregando: 'Carregando…',
    erro: 'Não foi possível carregar os agendamentos anteriores.',
    tentarDeNovo: 'Tentar de novo',
    nenhum: 'Você ainda não tem agendamentos anteriores.',
    mais: 'Carregar mais',
    carregandoMais: 'Carregando…',
  },
  agendar: {
    voltar: 'Voltar',
    fechar: 'Fechar',
    carregando: 'Carregando…',
    passos: ['Unidade', 'Serviços', 'Barbeiro e horário', 'Resumo'],
    passo: (n: number, total: number) => `Passo ${n} de ${total}`,
    erroAoCarregar: 'Não foi possível carregar. Verifique a conexão.',
    tentarDeNovo: 'Tentar de novo',
    unidade: { titulo: 'Onde você quer ser atendido?', vazio: 'Nenhuma unidade disponível agora.' },
    servicos: {
      titulo: 'Quais serviços?',
      ajuda: 'Pode escolher mais de um. Eles são feitos em sequência, com o mesmo barbeiro.',
      vazio: 'Nenhum serviço disponível nesta unidade agora.',
      continuar: 'Continuar',
      duracao: (minutos: number) => `${minutos} min`,
    },
    barbeiro: {
      rotulo: 'Barbeiro',
      qualquerUm: 'Qualquer um',
      qualquerUmAjuda: 'Quem estiver livre no horário, com menos atendimentos no dia.',
      vazio: 'Nenhum barbeiro desta unidade faz todos esses serviços juntos.',
    },
    horario: {
      titulo: 'Com quem e quando?',
      dia: 'Dia',
      horarios: 'Horários livres',
      nenhum: 'Nenhum horário livre neste dia. Tente outro dia.',
      carregando: 'Procurando horários…',
      erro: 'Não foi possível carregar os horários.',
    },
    resumo: {
      titulo: 'Confira o agendamento',
      unidade: 'Unidade',
      quando: 'Quando',
      barbeiro: 'Barbeiro',
      servicos: 'Serviços',
      total: 'A pagar na barbearia',
      qualquerUm: 'Qualquer um (definido ao confirmar)',
      coberto: 'Coberto pela assinatura',
      aPartirDe: (valor: string) => `a partir de ${valor}`,
      pagamento: 'O pagamento é feito na barbearia, em dinheiro, Pix ou cartão.',
      confirmar: 'Confirmar agendamento',
      confirmando: 'Agendando…',
      limiteAtingido:
        'Seu plano já tem o máximo de agendamentos futuros. Para agendar agora, cancele um deles ou peça à barbearia para agendar como avulso.',
      semCredito: (servicos: string) =>
        `Os créditos de ${servicos} acabaram neste ciclo. Para agendar, peça à barbearia para agendar como avulso.`,
    },
    criado: {
      titulo: 'Agendamento confirmado',
      subtitulo: 'Ele já aparece na sua tela inicial.',
      voltar: 'Voltar para o início',
    },
  },
}

export const errosDoAgendamento: MapaDeErros = {
  HORARIO_INDISPONIVEL: {
    titulo: 'Esse horário acabou de ser ocupado.',
    mensagem: 'Escolha outro horário.',
  },
  AGENDAMENTO_SOBREPOSTO_CONTA: {
    titulo: 'Você já tem um agendamento nesse horário.',
    mensagem: 'Escolha outro horário.',
  },
  ANTECEDENCIA_INSUFICIENTE: {
    titulo: 'É preciso agendar com pelo menos 1 hora de antecedência.',
    mensagem: 'Escolha outro horário.',
  },
  FORA_DO_HORIZONTE: { titulo: 'Dá para agendar até um mês à frente.' },
  BARBEIRO_INDISPONIVEL: {
    titulo: 'Esse barbeiro não está mais disponível para esses serviços.',
    mensagem: 'Escolha outro barbeiro.',
  },
  SERVICO_INATIVO: {
    titulo: 'Um dos serviços não está mais disponível.',
    mensagem: 'Escolha os serviços de novo.',
  },
  SALDO_INSUFICIENTE: {
    titulo: 'Os créditos da sua assinatura para esse serviço acabaram neste ciclo.',
    mensagem: 'Para agendar, peça à barbearia para agendar como avulso.',
  },
  LIMITE_AGENDAMENTOS_FUTUROS: {
    titulo: 'Seu plano já tem o máximo de agendamentos futuros.',
    mensagem: 'Cancele um deles ou peça à barbearia para agendar como avulso.',
  },
}

export const errosDoCancelamento: MapaDeErros = {
  JA_COMECOU: {
    titulo: 'O horário já começou.',
    mensagem: 'Depois do início, só a barbearia pode cancelar.',
  },
  STATUS_INVALIDO: { titulo: 'Este agendamento já foi finalizado e não pode mais ser cancelado.' },
  PAGAMENTO_VALIDO: {
    titulo: 'Este atendimento já tem pagamento registrado.',
    mensagem: 'Fale com a barbearia.',
  },
  NAO_ENCONTRADO: { titulo: 'Este agendamento não foi encontrado.' },
}
