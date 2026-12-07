import type { MapaDeErros } from '@/lib/erros'
import { formatarData } from '@bladeflow/dominio'

export const textos = {
  titulo: 'Clientes',
  busca: 'Buscar por nome ou telefone',
  buscaCurta: 'Digite pelo menos 3 letras ou números.',
  filtro: 'Assinatura',
  filtros: {
    TODOS: 'Todos',
    COM: 'Com assinatura',
    SEM: 'Sem assinatura',
    EXPIRADA: 'Expirada ou cancelada',
  },
  colunas: ['Cliente', 'Assinatura', 'Último atendimento', 'Próximo agendamento'],
  verFicha: 'Ver ficha',
  verFichaDe: (nome: string) => `Ver ficha de ${nome}`,
  semAssinatura: 'Sem assinatura',
  semAcessoAoApp: 'Sem acesso ao app',
  nenhum: '—',
  vazio: 'Nenhum cliente encontrado.',
  vazioSemFiltro: 'Nenhum cliente cadastrado ainda.',
  erro: 'Não foi possível carregar os clientes.',
  tentarDeNovo: 'Tentar de novo',
  pagina: (atual: number, total: number) => `Página ${atual} de ${total}`,
  total: (n: number) => (n === 1 ? '1 cliente' : `${n} clientes`),
  situacao: (situacao: string | undefined, validoAte: string) => {
    const data = validoAte ? formatarData(validoAte) : ''
    switch (situacao) {
      case 'VENCE_HOJE':
        return 'Vence hoje'
      case 'VENCE_AMANHA':
        return 'Vence amanhã'
      case 'RENOVADA':
        return 'Renovada'
      case 'CANCELAMENTO_AGENDADO':
        return `Cancelamento agendado · até ${data}`
      case 'EXPIRADA':
        return `Expirada em ${data}`
      case 'CANCELADA':
        return `Cancelada em ${data}`
      default:
        return `Ativa · até ${data}`
    }
  },
  ficha: {
    voltar: 'Clientes',
    erro: 'Não foi possível carregar a ficha.',
    naoEncontrado: 'Cliente não encontrado.',
    assinatura: 'Assinatura',
    semAssinatura: 'Este cliente não tem assinatura.',
    cicloAtual: (n: number, de: string, ate: string) => `Ciclo ${n} · ${de} a ${ate}`,
    cicloFuturo: (n: number, de: string) => `Ciclo ${n} já pago, começa em ${de}`,
    semCicloAtual: 'Nenhum ciclo em vigor.',
    saldos: 'Saldo por serviço',
    usado: (n: number) => `${n} usado${n === 1 ? '' : 's'}`,
    reservado: (n: number) => `${n} reservado${n === 1 ? '' : 's'}`,
    disponivel: (n: number, total: number) => `${n} de ${total} disponíve${n === 1 ? 'l' : 'is'}`,
    ilimitado: (max: number) =>
      `Ilimitado · até ${max} agendamento${max === 1 ? '' : 's'} futuro${max === 1 ? '' : 's'}`,
    dados: 'Dados do cliente',
    nome: 'Nome',
    telefone: 'Telefone',
    telefoneAjuda: 'O telefone é o login do cliente e não muda por aqui.',
    acessoAoApp: 'Acesso ao app',
    comAcesso: 'Tem senha e entra no app',
    semAcesso: 'Sem acesso ao app (cadastrado pela recepção)',
    observacoes: 'Observações',
    observacoesAjuda: 'Preferências de atendimento. Não registre dados de saúde.',
    observacoesContador: (n: number) => `${n}/500`,
    nomeObrigatorio: 'Informe o nome (até 120 caracteres).',
    observacoesLongas: 'Escreva até 500 caracteres.',
    salvar: 'Salvar',
    salvando: 'Salvando…',
    salvo: 'Dados do cliente salvos',
    atendimentos: 'Histórico de atendimentos',
    colunasAtendimentos: ['Data', 'Serviços', 'Barbeiro · unidade', 'Status', 'Valor'],
    semAtendimentos: 'Nenhum atendimento ainda.',
    erroAtendimentos: 'Não foi possível carregar o histórico.',
    ciclos: 'Histórico de ciclos',
    colunasCiclos: ['Ciclo', 'Período', 'Preço pago', 'Pagamento'],
    semPagamento: 'Sem pagamento registrado',
    pagamento: (forma: string, gorjeta: string | null) =>
      gorjeta ? `${forma} · ${gorjeta} de gorjeta` : forma,
    erroCiclos: 'Não foi possível carregar os ciclos.',
    semBarbeiro: 'Sem barbeiro',
    coberto: 'Assinatura',
  },
  erros: {
    VALIDACAO: { titulo: 'Confira os dados' },
    NAO_ENCONTRADO: { titulo: 'Cliente não encontrado' },
  } satisfies MapaDeErros,
}
