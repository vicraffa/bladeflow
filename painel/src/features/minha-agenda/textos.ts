export const textos = {
  titulo: 'Minha agenda',
  resumo: (hoje: boolean, n: number) =>
    `${hoje ? 'Hoje · ' : ''}${n} ${n === 1 ? 'atendimento' : 'atendimentos'}`,
  semExpediente: 'Sem expediente neste dia.',
  semExpedienteDetalhe: 'Fora da sua jornada, unidade fechada ou sem cadastro de barbeiro.',
  erro: 'Não foi possível carregar a sua agenda.',
  tentarDeNovo: 'Tentar de novo',
  hoje: 'Hoje',
  soLeitura: 'Só consulta: a recepção muda status, horários e pagamentos.',
  comeca: (hora: string) => `Começa às ${hora}.`,
  comecou: (hora: string) => `Começou às ${hora}.`,
  naoAtualizado: 'O status não foi atualizado depois do horário; a recepção corrige.',
  semPagamento: 'A recepção registra o pagamento ao final do atendimento.',
}
