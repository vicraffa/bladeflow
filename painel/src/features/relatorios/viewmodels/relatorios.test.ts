import { act, renderHook, waitFor } from '@testing-library/react'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'
import { criarEmbrulho } from '@/testes/renderizar'
import { exemplos, json, servidor, sessaoCom } from '@/testes/servidor'
import { enderecoDoCsv } from '../model/relatorios'
import { erroDoPeriodo, periodoDoAtalho, useFiltroDoRelatorio } from './periodo'
import { useAbasDosRelatorios, useAssinaturasVM, useCaixaVM } from './visoes'

const espacos = (s: string) => s.replace(/\s/g, ' ')

describe('período', () => {
  it('atalhos a partir de hoje', () => {
    expect(periodoDoAtalho('hoje', '2026-12-07')).toEqual({ de: '2026-12-07', ate: '2026-12-07' })
    expect(periodoDoAtalho('7dias', '2026-12-07')).toEqual({ de: '2026-12-01', ate: '2026-12-07' })
    expect(periodoDoAtalho('mes', '2026-12-07')).toEqual({ de: '2026-12-01', ate: '2026-12-07' })
    expect(periodoDoAtalho('mes-passado', '2026-03-15')).toEqual({
      de: '2026-02-01',
      ate: '2026-02-28',
    })
    expect(periodoDoAtalho('mes-passado', '2026-01-10')).toEqual({
      de: '2025-12-01',
      ate: '2025-12-31',
    })
  })

  it('personalizado validado como na API', () => {
    expect(erroDoPeriodo('2026-12-07', '2026-12-01')).toBe('O fim vem antes do início.')
    expect(erroDoPeriodo('2026-01-01', '2027-01-02')).toBe('O período pode ter no máximo 366 dias.')
    expect(erroDoPeriodo('2026-01-01', '2026-12-31')).toBeNull()
  })

  it('lê e grava na URL, com a unidade do topo; período inválido não consulta', () => {
    const { result } = renderHook(() => useFiltroDoRelatorio(new Date('2026-12-07T15:00:00Z')), {
      wrapper: criarEmbrulho('/relatorios/caixa?unidade=10'),
    })
    expect(result.current.atalho).toBe('mes')
    expect(result.current.filtro).toEqual({ de: '2026-12-01', ate: '2026-12-07', unidadeId: 10 })
    act(() => result.current.escolherAtalho('personalizado'))
    expect(result.current.de).toBe('2026-12-01')
    act(() => result.current.mudarAte('2026-11-01'))
    expect(result.current.erro).toBe('O fim vem antes do início.')
    expect(result.current.filtro).toBeNull()
  })
})

describe('visões', () => {
  it('abas por perfil: atendente só o caixa', async () => {
    sessaoCom(exemplos.atendente)
    const atendente = renderHook(() => useAbasDosRelatorios(), { wrapper: criarEmbrulho() })
    await waitFor(() => expect(atendente.result.current).toEqual(['caixa']))
    sessaoCom(exemplos.admin)
    const admin = renderHook(() => useAbasDosRelatorios(), { wrapper: criarEmbrulho() })
    await waitFor(() => expect(admin.result.current).toEqual(['caixa', 'producao', 'assinaturas']))
  })

  it('caixa com totais, formas e linhas formatadas, e o CSV com os filtros', async () => {
    servidor.use(
      http.get('/v1/relatorios/caixa', () =>
        json({
          totais: {
            atendimentos: '40.00',
            assinaturas: '99.90',
            total: '139.90',
            gorjeta: '5.00',
            pagamentos: 2,
          },
          porForma: [{ forma: 'PIX', total: '139.90', gorjeta: '5.00', pagamentos: 2 }],
          linhas: [
            {
              data: '2026-12-07',
              unidadeId: 10,
              unidade: 'Centro',
              forma: 'PIX',
              atendimentos: '40.00',
              assinaturas: '0.00',
              total: '40.00',
              gorjeta: '5.00',
              pagamentos: 1,
            },
          ],
        }),
      ),
    )
    const filtro = { de: '2026-12-01', ate: '2026-12-07', unidadeId: 10 }
    const { result } = renderHook(() => useCaixaVM(filtro), { wrapper: criarEmbrulho() })
    await waitFor(() => expect(result.current.carregando).toBe(false))
    expect(espacos(result.current.cartoes[0]!.valor)).toBe('R$ 139,90')
    expect(result.current.cartoes[0]!.detalhe).toBe('2 pagamentos')
    expect(result.current.porForma[0]!.forma).toBe('Pix')
    expect(result.current.linhas[0]).toMatchObject({ data: '07/12/2026', forma: 'Pix' })
    expect(result.current.csv).toBe(
      '/v1/relatorios/caixa.csv?de=2026-12-01&ate=2026-12-07&unidadeId=10',
    )
  })

  it('assinaturas: créditos com ilimitado e link para a ficha de quem vence', async () => {
    servidor.use(
      http.get('/v1/relatorios/assinaturas', () =>
        json({
          totais: { ativas: 1, vendidas: 1, renovadas: 0, canceladas: 0, receita: '99.90' },
          porPlano: [],
          vencendoNaSemana: [
            {
              assinaturaId: 4,
              clienteId: 7,
              cliente: 'Diego',
              plano: 'Mensal',
              ultimoDia: '2026-12-10',
              cancelamentoAgendado: true,
            },
          ],
          creditos: [
            {
              servicoId: 1,
              servico: 'Corte',
              usados: 1,
              reservados: 2,
              totalDosCiclos: 4,
              ilimitado: false,
            },
            {
              servicoId: 2,
              servico: 'Barba',
              usados: 0,
              reservados: 0,
              totalDosCiclos: 0,
              ilimitado: true,
            },
          ],
        }),
      ),
    )
    const { result } = renderHook(() => useAssinaturasVM({ de: '2026-12-01', ate: '2026-12-07' }), {
      wrapper: criarEmbrulho(),
    })
    await waitFor(() => expect(result.current.carregando).toBe(false))
    expect(result.current.creditos.map((c) => c.total)).toEqual(['4', 'Ilimitado'])
    expect(result.current.vencendo[0]).toMatchObject({
      linkDaFicha: '/clientes/7',
      ultimoDia: '10/12/2026',
      cancelamentoAgendado: true,
    })
  })

  it('CSV da produção leva o barbeiro', () => {
    expect(enderecoDoCsv('producao', { de: '2026-12-01', ate: '2026-12-07', barbeiroId: 3 })).toBe(
      '/v1/relatorios/producao.csv?de=2026-12-01&ate=2026-12-07&barbeiroId=3',
    )
  })
})
