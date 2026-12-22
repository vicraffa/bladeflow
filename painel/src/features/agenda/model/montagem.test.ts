import { describe, expect, it } from 'vitest'
import type { Agendamento } from '@/shared/model/agendamento'
import type { Grade } from './agenda'
import { itensDaLista, limitesDaGrade, montarColunas, SEM_BARBEIRO, subtrair } from './montagem'
import { horariosDoEncaixe } from '../viewmodels/useNovoAgendamentoVM'
import { avisoDoCredito } from '../viewmodels/useDetalheVM'

const DIA = '2026-12-07'
const ROTULOS = { semBarbeiro: 'Sem barbeiro', foraDaUnidade: 'Fora', semExpediente: 'Sem' }

function agendamento(parcial: Partial<Agendamento>): Agendamento {
  return {
    id: 1,
    barbeiroId: 1,
    barbeiroNome: 'Ana',
    clienteNome: 'Diego',
    inicio: `${DIA}T10:00:00-03:00`,
    fim: `${DIA}T10:30:00-03:00`,
    status: 'AGENDADO',
    itens: [{ servicoId: 1, nome: 'Corte', preco: '40.00', duracaoMinutos: 30, coberto: false }],
    ...parcial,
  }
}

const grade: Grade = {
  data: DIA,
  funcionamento: [{ inicio: '09:00', fim: '19:00' }],
  barbeiros: [
    {
      id: 1,
      nome: 'Ana',
      expediente: [
        { inicio: '09:00', fim: '12:00' },
        { inicio: '13:00', fim: '18:00' },
      ],
      bloqueios: [
        { inicio: `${DIA}T15:00:00-03:00`, fim: `${DIA}T16:00:00-03:00`, motivo: 'Médico' },
      ],
    },
  ],
}

describe('montagem da agenda do dia', () => {
  it('subtrai ocupados das faixas', () => {
    expect(
      subtrair(
        [{ inicio: '09:00', fim: '12:00' }],
        [
          { inicio: '10:00', fim: '10:30' },
          { inicio: '11:30', fim: '13:00' },
        ],
      ),
    ).toEqual([
      { inicio: '09:00', fim: '10:00' },
      { inicio: '10:30', fim: '11:30' },
    ])
  })

  it('grade vai de hora cheia a hora cheia e cobre agendamento fora do funcionamento', () => {
    expect(limitesDaGrade(grade, [])).toEqual({ inicio: '09:00', fim: '19:00' })
    expect(
      limitesDaGrade(grade, [
        {
          id: '1',
          inicio: '19:15',
          fim: '19:45',
          cliente: '',
          servicos: '',
          status: 'AGENDADO',
          etiquetas: [],
        },
      ]),
    ).toEqual({ inicio: '09:00', fim: '20:00' })
    expect(limitesDaGrade(undefined, [])).toEqual({ inicio: '08:00', fim: '20:00' })
  })

  it('coluna com fora da jornada, bloqueio com motivo, etiquetas e o cancelado reaproveitado escondido', () => {
    const colunas = montarColunas(
      grade,
      [
        agendamento({ id: 1, status: 'CANCELADO' }),
        agendamento({
          id: 2,
          encaixe: true,
          semPreferencia: true,
          itens: [{ nome: 'Corte', duracaoMinutos: 30, coberto: true, preco: '40.00' }],
        }),
        agendamento({
          id: 3,
          status: 'CANCELADO',
          inicio: `${DIA}T14:00:00-03:00`,
          fim: `${DIA}T14:30:00-03:00`,
        }),
      ],
      DIA,
      { inicio: '09:00', fim: '19:00' },
      ROTULOS,
    )
    const ana = colunas[0]!
    expect(ana.jornada).toBe('09:00–12:00 · 13:00–18:00')
    expect(ana.foraDaJornada).toEqual([
      { inicio: '12:00', fim: '13:00' },
      { inicio: '18:00', fim: '19:00' },
    ])
    expect(ana.bloqueios).toEqual([{ inicio: '15:00', fim: '16:00', motivo: 'Médico' }])
    expect(ana.agendamentos.map((a) => a.id)).toEqual(['2', '3'])
    expect(ana.agendamentos[0]!.etiquetas).toEqual(['ENCAIXE', 'ASSINATURA', 'QUALQUER_UM'])
  })

  it('sem barbeiro e barbeiro que saiu da unidade ganham coluna própria', () => {
    const colunas = montarColunas(
      grade,
      [
        agendamento({ id: 4, barbeiroId: undefined }),
        agendamento({ id: 5, barbeiroId: 9, barbeiroNome: 'Rui' }),
      ],
      DIA,
      { inicio: '09:00', fim: '19:00' },
      ROTULOS,
    )
    expect(colunas.map((c) => c.barbeiroId)).toEqual(['1', '9', SEM_BARBEIRO])
    expect(colunas[1]!.nome).toBe('Rui')
    expect(colunas[2]!.agendamentos[0]!.status).toBe('SEM_BARBEIRO')
  })

  it('lista do celular: livres do expediente, linha de agora e livre que já passou cortado', () => {
    const [ana] = montarColunas(
      grade,
      [agendamento({})],
      DIA,
      { inicio: '09:00', fim: '19:00' },
      ROTULOS,
    )
    const itens = itensDaLista(ana!, '09:20', '09:30')
    expect(
      itens.map((i) => (i.tipo === 'livre' ? `livre ${i.faixa.inicio}–${i.faixa.fim}` : i.tipo)),
    ).toEqual([
      'agora',
      'livre 09:30–10:00',
      'agendamento',
      'livre 10:30–12:00',
      'fora-da-jornada',
      'livre 13:00–15:00',
      'bloqueio',
      'livre 16:00–18:00',
      'fora-da-jornada',
    ])
  })
})

describe('encaixe', () => {
  it('ocupado fica riscado; fora da jornada e bloqueio pedem confirmação', () => {
    const opcoes = horariosDoEncaixe(
      [{ inicio: '11:00', fim: '13:30' }],
      [{ inicio: '09:00', fim: '12:00' }],
      [{ inicio: '13:00', fim: '13:30' }],
      [{ inicio: '11:00', fim: '11:30' }],
      30,
    )
    expect(opcoes.map((o) => `${o.hora} ${o.estado}`)).toEqual([
      '11:00 indisponivel',
      '11:15 indisponivel',
      '11:30 livre',
      '11:45 encaixe',
      '12:00 encaixe',
      '12:15 encaixe',
      '12:30 encaixe',
      '12:45 encaixe',
      '13:00 encaixe',
    ])
  })
})

describe('aviso do crédito no cancelamento (SPEC 4.3)', () => {
  const coberto = agendamento({
    inicio: '2026-12-07T13:00:00Z',
    itens: [{ nome: 'Corte', coberto: true }],
  })

  it('barbearia devolve; cliente dentro da antecedência devolve; fora não', () => {
    expect(
      avisoDoCredito(coberto, 'barbearia', 24, new Date('2026-12-07T12:00:00Z')).foraDoPrazo,
    ).toBe(false)
    expect(
      avisoDoCredito(coberto, 'cliente', 24, new Date('2026-12-06T13:00:00Z')).foraDoPrazo,
    ).toBe(false)
    const fora = avisoDoCredito(coberto, 'cliente', 24, new Date('2026-12-06T13:01:00Z'))
    expect(fora.foraDoPrazo).toBe(true)
    expect(fora.texto).toMatch(/não volta/)
  })

  it('sem item coberto não fala de crédito', () => {
    expect(avisoDoCredito(agendamento({}), 'cliente', 24, new Date()).texto).toMatch(/Sem crédito/)
  })
})

describe('regressões (PR #18)', () => {
  it('a coluna "Sem barbeiro" não oferece horário livre nem fica toda cinza', () => {
    const colunas = montarColunas(
      grade,
      [agendamento({ id: 4, barbeiroId: undefined })],
      DIA,
      { inicio: '09:00', fim: '19:00' },
      ROTULOS,
    )
    const semBarbeiro = colunas.find((c) => c.barbeiroId === SEM_BARBEIRO)!
    expect(semBarbeiro.foraDaJornada).toEqual([])
    expect(itensDaLista(semBarbeiro, null).map((i) => i.tipo)).toEqual(['agendamento'])
  })
})

describe('achado 3: livres da lista do celular respeitam o mínimo para agendar', () => {
  const [ana] = montarColunas(grade, [], DIA, { inicio: '09:00', fim: '19:00' }, ROTULOS)

  it('dia passado não oferece livre', () => {
    expect(itensDaLista(ana!, null, '24:00').some((i) => i.tipo === 'livre')).toBe(false)
  })

  it('hoje, o livre começa 1 h depois de agora, na grade de 15 min', () => {
    const livres = itensDaLista(ana!, '09:20', '10:30').filter((i) => i.tipo === 'livre')
    expect(livres[0]).toEqual({ tipo: 'livre', faixa: { inicio: '10:30', fim: '12:00' } })
  })
})
