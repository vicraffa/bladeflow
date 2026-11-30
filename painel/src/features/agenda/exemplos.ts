// Dados de exemplo da Agenda (os mesmos da tela 02 do Figma), para a prévia e os testes.
// Nomes fictícios.
import type { AgendamentoNaAgenda, ColunaDeBarbeiro, ItemDaListaDoDia } from './tipos'

function ag(
  id: string,
  inicio: string,
  fim: string,
  cliente: string,
  status: AgendamentoNaAgenda['status'] = 'AGENDADO',
  servicos = 'Corte',
  etiquetas: AgendamentoNaAgenda['etiquetas'] = [],
): AgendamentoNaAgenda {
  return { id, inicio, fim, cliente, status, servicos, etiquetas }
}

export const colunasDeExemplo: ColunaDeBarbeiro[] = [
  {
    barbeiroId: '1',
    nome: 'João Lima',
    jornada: '08:00–17:00',
    foraDaJornada: [
      { inicio: '12:00', fim: '13:00' },
      { inicio: '17:00', fim: '19:00' },
    ],
    bloqueios: [],
    agendamentos: [
      ag('a1', '08:00', '08:45', 'Rafael Souza', 'CONCLUIDO', 'Corte + barba', ['ASSINATURA']),
      ag('a2', '09:00', '09:30', 'Bruno Martins', 'CONCLUIDO'),
      ag('a3', '09:45', '10:15', 'Carlos Mendes', 'NAO_COMPARECEU', 'Barba'),
      ag('a4', '10:30', '11:30', 'Diego Rocha', 'AGENDADO', 'Corte + barba + sobrancelha', [
        'ASSINATURA',
      ]),
      ag('a5', '13:00', '13:30', 'Felipe Nunes'),
      ag('a6', '14:00', '14:45', 'Gustavo Lima', 'AGENDADO', 'Corte + barba', ['QUALQUER_UM']),
    ],
  },
  {
    barbeiroId: '2',
    nome: 'Pedro Alves',
    jornada: '09:00–19:00',
    foraDaJornada: [
      { inicio: '08:00', fim: '09:00' },
      { inicio: '13:00', fim: '14:00' },
    ],
    bloqueios: [],
    agendamentos: [
      ag('b1', '09:00', '09:30', 'André Costa', 'CONCLUIDO'),
      ag('b2', '10:00', '10:30', 'Leonardo Cruz'),
      ag('b3', '11:00', '11:45', 'Mateus Oliveira', 'AGENDADO', 'Corte + barba', ['ENCAIXE']),
      ag('b4', '15:00', '15:30', 'Henrique Silva'),
      ag('b5', '16:00', '17:00', 'Paulo Reis', 'CANCELADO', 'Corte + barba'),
    ],
  },
  {
    barbeiroId: '3',
    nome: 'Lucas Ferreira',
    jornada: '08:00–16:00',
    foraDaJornada: [
      { inicio: '12:00', fim: '13:00' },
      { inicio: '16:00', fim: '19:00' },
    ],
    bloqueios: [],
    agendamentos: [
      ag('c1', '08:00', '08:30', 'Vinícius Prado', 'NAO_ATUALIZADO'),
      ag('c2', '09:00', '09:45', 'Eduardo Pires', 'CONCLUIDO', 'Corte + barba', ['ASSINATURA']),
      ag('c3', '10:30', '11:00', 'Ricardo Alves'),
      ag('c4', '14:00', '14:30', 'Samuel Torres'),
    ],
  },
  {
    barbeiroId: '4',
    nome: 'Marcos Dias',
    jornada: '10:00–19:00',
    foraDaJornada: [{ inicio: '08:00', fim: '10:00' }],
    bloqueios: [{ inicio: '15:00', fim: '16:00', motivo: 'consulta médica' }],
    agendamentos: [
      ag('d1', '10:00', '10:30', 'Igor Santos', 'CONCLUIDO'),
      ag('d2', '11:30', '12:15', 'Otávio Lopes', 'AGENDADO', 'Corte + barba'),
      ag('d3', '17:00', '17:30', 'Caio Moreira'),
    ],
  },
]

export const listaDoDiaDeExemplo: ItemDaListaDoDia[] = [
  ...(colunasDeExemplo[0]?.agendamentos.slice(0, 3) ?? []).map(
    (a) => ({ tipo: 'agendamento', agendamento: a }) as const,
  ),
  { tipo: 'agora', hora: '10:40' },
  ...(colunasDeExemplo[0]?.agendamentos.slice(3, 4) ?? []).map(
    (a) => ({ tipo: 'agendamento', agendamento: a }) as const,
  ),
  { tipo: 'livre', faixa: { inicio: '11:30', fim: '12:00' } },
  { tipo: 'fora-da-jornada', faixa: { inicio: '12:00', fim: '13:00' } },
  ...(colunasDeExemplo[0]?.agendamentos.slice(4) ?? []).map(
    (a) => ({ tipo: 'agendamento', agendamento: a }) as const,
  ),
]
