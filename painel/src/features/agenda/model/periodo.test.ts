import { describe, expect, it } from 'vitest'
import type { Agendamento } from '@/shared/model/agendamento'
import { SEM_BARBEIRO } from './montagem'
import {
  andar,
  barbeirosDoDia,
  contarPorDia,
  diasDaSemana,
  diasDoMes,
  semanasDoMes,
  somarMeses,
  tituloDaSemana,
  tituloDoMes,
} from './periodo'

function ag(parcial: Partial<Agendamento>): Agendamento {
  return {
    id: 1,
    barbeiroId: 1,
    barbeiroNome: 'Ana',
    inicio: '2026-12-14T10:00:00-03:00',
    fim: '2026-12-14T10:30:00-03:00',
    status: 'AGENDADO',
    ...parcial,
  }
}

describe('datas do período', () => {
  it('semana de segunda a domingo, de qualquer dia dela', () => {
    expect(diasDaSemana('2026-12-16')).toEqual([
      '2026-12-14',
      '2026-12-15',
      '2026-12-16',
      '2026-12-17',
      '2026-12-18',
      '2026-12-19',
      '2026-12-20',
    ])
    expect(diasDaSemana('2026-12-20')[0]).toBe('2026-12-14')
    expect(diasDaSemana('2026-12-14')[6]).toBe('2026-12-20')
  })

  it('título da semana dentro do mês, entre meses e entre anos', () => {
    expect(tituloDaSemana(diasDaSemana('2026-12-16'))).toBe('14 a 20 de dezembro')
    expect(tituloDaSemana(diasDaSemana('2026-11-30'))).toBe('30 de novembro a 6 de dezembro')
    expect(tituloDaSemana(diasDaSemana('2026-12-31'))).toBe(
      '28 de dezembro de 2026 a 3 de janeiro de 2027',
    )
  })

  it('mês inteiro e calendário com os dias de fora vazios', () => {
    expect(diasDoMes('2027-02-10')).toHaveLength(28)
    expect(tituloDoMes('2026-12-10')).toBe('Dezembro de 2026')
    const dezembro = semanasDoMes('2026-12-10') // 1º de dezembro de 2026 é terça
    expect(dezembro).toHaveLength(5)
    expect(dezembro[0]?.slice(0, 2)).toEqual([null, '2026-12-01'])
    expect(dezembro[4]?.slice(3)).toEqual(['2026-12-31', null, null, null])
    expect(semanasDoMes('2027-02-01')).toHaveLength(4) // começa na segunda e tem 28 dias
  })

  it('andar um mês prende ao último dia', () => {
    expect(somarMeses('2027-01-31', 1)).toBe('2027-02-28')
    expect(somarMeses('2026-12-14', 1)).toBe('2027-01-14')
    expect(somarMeses('2027-01-14', -1)).toBe('2026-12-14')
    expect(andar('semana', '2026-12-16', -1)).toBe('2026-12-09')
    expect(andar('mes', '2026-03-31', -1)).toBe('2026-02-28')
    expect(andar('dia', '2026-12-31', 1)).toBe('2027-01-01')
  })
})

describe('contarPorDia', () => {
  const dias = diasDaSemana('2026-12-14')
  const unidade = [
    { id: 1, nome: 'Ana' },
    { id: 2, nome: 'Bruno' },
  ]

  it('sem cancelados, na ordem do Dia: unidade, quem saiu e sem barbeiro por último', () => {
    const c = contarPorDia(
      [
        ag({ id: 1 }),
        ag({ id: 2, inicio: '2026-12-15T10:00:00-03:00' }),
        ag({ id: 3, status: 'CANCELADO' }),
        ag({ id: 4, barbeiroId: undefined, barbeiroNome: undefined }),
        ag({ id: 5, barbeiroId: 9, barbeiroNome: 'Caio' }),
        ag({ id: 6, status: 'CONCLUIDO' }),
      ],
      unidade,
      dias,
      'Sem barbeiro',
    )
    expect(c.linhas.map((l) => [l.nome, l.total])).toEqual([
      ['Ana', 3],
      ['Bruno', 0],
      ['Caio', 1],
      ['Sem barbeiro', 1],
    ])
    expect(c.linhas[0]?.porDia).toEqual({ '2026-12-14': 2, '2026-12-15': 1 })
    expect(c.linhas[3]?.barbeiroId).toBe(SEM_BARBEIRO)
    expect(c.totalPorDia).toEqual({ '2026-12-14': 4, '2026-12-15': 1 })
    expect(c.total).toBe(5)
  })

  it('conta pelo dia de São Paulo, não pelo dia em UTC', () => {
    // 22:30 de segunda em São Paulo já é terça em UTC.
    const c = contarPorDia([ag({ inicio: '2026-12-15T01:30:00Z' })], unidade, dias, 'Sem barbeiro')
    expect(c.totalPorDia).toEqual({ '2026-12-14': 1 })
  })

  it('ignora o que cai fora do período e não cria linha "Sem barbeiro" só com cancelado', () => {
    const c = contarPorDia(
      [
        ag({ inicio: '2026-12-21T10:00:00-03:00', barbeiroId: 9, barbeiroNome: 'Caio' }),
        ag({ barbeiroId: undefined, status: 'CANCELADO' }),
      ],
      unidade,
      dias,
      'Sem barbeiro',
    )
    expect(c.linhas.map((l) => l.nome)).toEqual(['Ana', 'Bruno'])
    expect(c.total).toBe(0)
  })

  it('barbeiros do dia: quem tem mais primeiro, sem quem não tem nenhum', () => {
    const c = contarPorDia(
      [ag({ id: 1 }), ag({ id: 2, barbeiroId: 2 }), ag({ id: 3, barbeiroId: 2 })],
      unidade,
      dias,
      'Sem barbeiro',
    )
    expect(barbeirosDoDia(c, '2026-12-14').map((b) => [b.nome, b.quantidade])).toEqual([
      ['Bruno', 2],
      ['Ana', 1],
    ])
    expect(barbeirosDoDia(c, '2026-12-15')).toEqual([])
  })
})
