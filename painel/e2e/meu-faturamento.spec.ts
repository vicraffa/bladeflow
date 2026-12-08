// E2E do Meu faturamento (rodada 4): o barbeiro vê a própria produção no período e baixa o CSV.
// Preparo pela API como ADMIN; o atendimento é concluído no banco (não há relógio no E2E).
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api, barbeiroDaSessao } from './apoio'
import { SESSAO, sql } from './ambiente'

test.describe.configure({ mode: 'serial' })

const amanha = agoraEmSaoPaulo(1)

test.describe('preparo', () => {
  test.use({ storageState: SESSAO.admin })

  test('um atendimento concluído hoje com o barbeiro', async ({ page }) => {
    await page.goto('/agenda')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({
      diaSemana: d,
      inicio: '06:00',
      fim: '22:00',
    }))
    const unidade = (
      await api<{ id: number }>(page, 'POST', '/v1/unidades', {
        nome: 'Unidade Faturamento E2E',
        endereco: 'Rua da Produção, 1',
        telefone: '1133338888',
        antecedenciaCancelamentoHoras: 24,
      })
    ).id
    await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
    const servico = (
      await api<{ id: number }>(page, 'POST', '/v1/servicos', {
        nome: 'Corte Faturamento E2E',
        duracaoMinutos: 30,
        precoReferencia: '40.00',
      })
    ).id
    const barbeiro = await barbeiroDaSessao(page, unidade)
    await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
      { servicoId: servico, preco: '40.00' },
    ])
    await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
    const cliente = (
      await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
        nome: 'Cliente Faturamento E2E',
        telefone: '11988880091',
      })
    ).cliente.id
    const { id } = await api<{ id: number }>(page, 'POST', '/v1/agendamentos', {
      unidadeId: unidade,
      servicoIds: [servico],
      barbeiroId: barbeiro,
      clienteId: cliente,
      inicio: `${amanha.data}T07:00:00-03:00`,
    })
    sql(
      `UPDATE agendamento SET inicio = inicio - interval '1 day', fim = fim - interval '1 day',
              status = 'CONCLUIDO' WHERE id = ${id}`,
    )
  })
})

test.describe('barbeiro', () => {
  test.use({ storageState: SESSAO.barbeiro })

  test('vê a própria produção e baixa o CSV', async ({ page }) => {
    await page.goto('/meu-faturamento?periodo=hoje')
    await expect(page.getByText('1 atendimento')).toBeVisible()
    await expect(page.getByText(/R\$\s40,00/).first()).toBeVisible()
    await expect(page.getByRole('navigation', { name: 'Relatórios' })).toHaveCount(0)
    const [download] = await Promise.all([
      page.waitForEvent('download'),
      page.getByRole('link', { name: 'Exportar CSV' }).click(),
    ])
    expect(download.suggestedFilename()).toMatch(/^producao-.*\.csv$/)
  })
})
