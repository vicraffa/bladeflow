import { describe, expect, it } from 'vitest'
import {
  deCentavos,
  emCentavos,
  dataCivilEmSaoPaulo,
  formatarData,
  formatarDataHora,
  formatarDataPorExtenso,
  formatarDinheiro,
  formatarHora,
  formatarTelefone,
  hojeEmSaoPaulo,
  instanteEmSaoPaulo,
  minutosDoDiaEmSaoPaulo,
  paraTextoDeValor,
  paraValorDaApi,
  somarDias,
} from '.'

const espaco = ' '

describe('dinheiro', () => {
  it('formata a string da API em reais', () => {
    expect(formatarDinheiro('59.90')).toBe(`R$${espaco}59,90`)
    expect(formatarDinheiro('0.00')).toBe(`R$${espaco}0,00`)
    expect(formatarDinheiro('1234.5')).toBe(`R$${espaco}1.234,50`)
  })

  it('recusa valor que não é número', () => {
    expect(() => formatarDinheiro('abc')).toThrow()
    expect(() => formatarDinheiro('')).toThrow()
  })

  it('converte o texto digitado para o formato da API, só com texto', () => {
    expect(paraValorDaApi('59,90')).toBe('59.90')
    expect(paraValorDaApi('59')).toBe('59.00')
    expect(paraValorDaApi('59.9')).toBe('59.90')
    expect(paraValorDaApi('007,5')).toBe('7.50')
    expect(paraValorDaApi('59,999')).toBeNull()
    expect(paraValorDaApi('-1')).toBeNull()
    expect(paraValorDaApi('')).toBeNull()
  })

  it('mostra o valor da API no campo com vírgula', () => {
    expect(paraTextoDeValor('59.90')).toBe('59,90')
  })
})

describe('datas em São Paulo', () => {
  it('formata instante em data e hora de São Paulo', () => {
    expect(formatarDataHora('2026-12-04T13:30:00Z')).toBe('04/12/2026 10:30')
    expect(formatarHora('2026-12-04T13:30:00Z')).toBe('10:30')
    expect(formatarHora('2026-12-04T10:30:00-03:00')).toBe('10:30')
  })

  it('formata data civil sem depender do fuso', () => {
    expect(formatarData('2026-12-04')).toBe('04/12/2026')
    expect(formatarDataPorExtenso('2026-12-04')).toBe('Sexta-feira, 4 de dezembro')
  })

  it('hoje em São Paulo vira o dia só à meia-noite de São Paulo', () => {
    // 23:59 de 04/12 em SP = 02:59 UTC de 05/12
    expect(hojeEmSaoPaulo(new Date('2026-12-05T02:59:59Z'))).toBe('2026-12-04')
    // 00:00 de 05/12 em SP = 03:00 UTC
    expect(hojeEmSaoPaulo(new Date('2026-12-05T03:00:00Z'))).toBe('2026-12-05')
    // 21:00 de 04/12 em SP ainda é 04/12, embora já seja 05/12 em UTC
    expect(hojeEmSaoPaulo(new Date('2026-12-05T00:00:00Z'))).toBe('2026-12-04')
  })

  it('minutos do dia usam a hora de parede de São Paulo', () => {
    expect(minutosDoDiaEmSaoPaulo(new Date('2026-12-04T13:40:00Z'))).toBe(10 * 60 + 40)
  })

  it('monta o instante com o deslocamento de São Paulo', () => {
    const iso = instanteEmSaoPaulo('2026-12-04', '10:00')
    expect(new Date(iso).toISOString()).toBe('2026-12-04T13:00:00.000Z')
    expect(iso).toMatch(/-03:00$/)
    expect(dataCivilEmSaoPaulo(iso)).toBe('2026-12-04')
  })
})

// Regressão: a lista e a edição de unidades mostravam o telefone cru (`+551133334444`).
describe('telefone', () => {
  it('formata celular e fixo do Brasil em E.164', () => {
    expect(formatarTelefone('+5511987654321')).toBe('(11) 98765-4321')
    expect(formatarTelefone('+551133334444')).toBe('(11) 3333-4444')
  })

  it('devolve como veio o que não é número do Brasil em E.164', () => {
    expect(formatarTelefone('+14155550100')).toBe('+14155550100')
    expect(formatarTelefone('')).toBe('')
  })
})

describe('centavos (só exibição)', () => {
  it('converte exato nos dois sentidos, sem erro de ponto flutuante', () => {
    expect(emCentavos('0.10') + emCentavos('0.20')).toBe(30)
    expect(deCentavos(emCentavos('40.00') + emCentavos('5.50'))).toBe('45.50')
    expect(deCentavos(7)).toBe('0.07')
  })

  it('recusa formato que não é o da API', () => {
    expect(() => emCentavos('40,00')).toThrow()
    expect(() => emCentavos('40.5')).toThrow()
    expect(() => deCentavos(-1)).toThrow()
  })
})

describe('somarDias', () => {
  it('soma e subtrai dias na data civil', () => {
    expect(somarDias('2026-12-04', 1)).toBe('2026-12-05')
    expect(somarDias('2026-12-04', -6)).toBe('2026-11-28')
  })

  it('vira o mês e o ano', () => {
    expect(somarDias('2026-12-31', 1)).toBe('2027-01-01')
    expect(somarDias('2026-03-01', -1)).toBe('2026-02-28')
    expect(somarDias('2028-03-01', -1)).toBe('2028-02-29')
  })
})
