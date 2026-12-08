// E2E dos Relatórios (rodada 6): a venda de uma assinatura entra no caixa e no relatório de
// assinaturas; o CSV baixa com os filtros; a atendente vê só o caixa. Preparo pela API.
import { expect, test } from '@playwright/test'
import { api } from './apoio'
import { SESSAO } from './ambiente'

test.describe.configure({ mode: 'serial' })

let unidade = 0

test.describe('ADMIN', () => {
  test.use({ storageState: SESSAO.admin })

  test('prepara a venda de uma assinatura no Pix', async ({ page }) => {
    await page.goto('/agenda')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    unidade = (
      await api<{ id: number }>(page, 'POST', '/v1/unidades', {
        nome: 'Unidade Relatórios E2E',
        endereco: 'Rua do Caixa, 1',
        telefone: '1133336666',
        antecedenciaCancelamentoHoras: 24,
      })
    ).id
    const servico = (
      await api<{ id: number }>(page, 'POST', '/v1/servicos', {
        nome: 'Corte Relatórios E2E',
        duracaoMinutos: 30,
        precoReferencia: '40.00',
      })
    ).id
    const plano = (
      await api<{ id: number }>(page, 'POST', '/v1/planos', {
        nome: 'Plano Relatórios E2E',
        preco: '89.90',
        duracaoMeses: 1,
        maxAgendamentosFuturos: 2,
        itens: [{ servicoId: servico, quantidadePorCiclo: 4 }],
      })
    ).id
    const cliente = (
      await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
        nome: 'Cliente Relatórios E2E',
        telefone: '11988880081',
      })
    ).cliente.id
    await api(page, 'POST', '/v1/assinaturas', {
      clienteId: cliente,
      planoId: plano,
      unidadeId: unidade,
      forma: 'PIX',
    })
  })

  test('caixa, abas e CSV', async ({ page }) => {
    test.skip(unidade === 0, 'Sem preparo.')
    await page.goto(`/relatorios?unidade=${unidade}`)
    await expect(page).toHaveURL(
      (url) => url.pathname === '/relatorios/caixa' && url.search === `?unidade=${unidade}`,
    )
    await expect(page.getByText('Total recebido')).toBeVisible()
    await expect(page.getByText(/R\$\s89,90/).first()).toBeVisible()
    await expect(page.getByRole('row', { name: /Unidade Relatórios E2E.*Pix/ })).toBeVisible()

    const [download] = await Promise.all([
      page.waitForEvent('download'),
      page.getByRole('link', { name: 'Exportar CSV' }).click(),
    ])
    expect(download.suggestedFilename()).toMatch(
      /^caixa-\d{4}-\d{2}-\d{2}-a-\d{4}-\d{2}-\d{2}\.csv$/,
    )

    await page.getByLabel('Período').selectOption('personalizado')
    await page.getByLabel('Até').fill('2020-01-01')
    await expect(page.getByRole('alert')).toHaveText('O fim vem antes do início.')
    await page.getByLabel('Período').selectOption('mes')

    await page.getByRole('link', { name: 'Assinaturas' }).last().click()
    await expect(page).toHaveURL(/\/relatorios\/assinaturas\?/)
    await expect(page.getByRole('row', { name: /Plano Relatórios E2E/ })).toBeVisible()
    await page.getByRole('link', { name: 'Produção' }).click()
    await expect(page.getByText('Nada no período.')).toBeVisible()
  })
})

test.describe('ATENDENTE', () => {
  test.use({ storageState: SESSAO.atendente })

  test('vê só o caixa', async ({ page }) => {
    await page.goto(`/relatorios/caixa?unidade=${unidade}`)
    await expect(page.getByText('Total recebido')).toBeVisible()
    await expect(page.getByRole('navigation', { name: 'Relatórios' })).toHaveCount(0)
  })
})
