// E2E dos Planos (painel, rodada 5): criar com serviço por ciclo e ilimitado, editar o preço,
// inativar (some do Contratar da ficha) e reativar. Preparo pela API.
import { expect, test } from '@playwright/test'
import { api } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

let cliente = 0

test('prepara serviços e um cliente', async ({ page }) => {
  await page.goto('/planos')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await api(page, 'POST', '/v1/servicos', {
    nome: 'Corte Planos E2E',
    duracaoMinutos: 30,
    precoReferencia: '40.00',
  })
  await api(page, 'POST', '/v1/servicos', {
    nome: 'Barba Planos E2E',
    duracaoMinutos: 15,
    precoReferencia: '25.00',
  })
  cliente = (
    await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
      nome: 'Cliente Planos E2E',
      telefone: '11988880059',
    })
  ).cliente.id
})

test('cria, edita, inativa e reativa um plano', async ({ page }) => {
  test.skip(cliente === 0, 'Sem preparo.')
  await page.goto('/planos')
  await page.getByRole('button', { name: 'Novo plano' }).click()
  const painel = page.getByRole('dialog', { name: 'Novo plano' })
  await painel.getByLabel('Nome').fill('Plano Planos E2E')
  await painel.getByLabel('Preço por ciclo (R$)').fill('69,90')
  await painel.getByRole('button', { name: 'Salvar' }).click()
  await expect(painel.getByText('Inclua pelo menos um serviço.')).toBeVisible()

  await painel.getByRole('checkbox', { name: 'Incluir Corte Planos E2E' }).click()
  await painel.getByLabel('Quantidade de Corte Planos E2E por ciclo').fill('4')
  await painel.getByRole('checkbox', { name: 'Incluir Barba Planos E2E' }).click()
  await painel.getByRole('checkbox', { name: 'Ilimitado: Barba Planos E2E' }).click()
  await painel.getByRole('button', { name: 'Salvar' }).click()
  await expect(page.getByText('Plano salvo', { exact: true })).toBeVisible()
  const linha = page.getByRole('row', { name: /Plano Planos E2E/ })
  await expect(linha.getByText('Corte Planos E2E 4', { exact: false })).toBeVisible()
  await expect(linha.getByText('Barba Planos E2E ilimitado', { exact: false })).toBeVisible()
  await expect(linha.getByText(/R\$\s69,90/)).toBeVisible()

  await linha.getByRole('button', { name: 'Editar Plano Planos E2E' }).click()
  const edicao = page.getByRole('dialog', { name: 'Editar plano' })
  await expect(edicao.getByText(/ciclos já pagos não mudam/)).toBeVisible()
  await edicao.getByLabel('Preço por ciclo (R$)').fill('74,90')
  await edicao.getByRole('button', { name: 'Salvar' }).click()
  await expect(linha.getByText(/R\$\s74,90/)).toBeVisible()

  await linha.getByRole('button', { name: 'Editar Plano Planos E2E' }).click()
  await edicao.getByRole('button', { name: 'Inativar plano' }).click()
  await edicao.getByRole('button', { name: 'Confirmar inativação' }).click()
  await expect(page.getByText('Plano inativado', { exact: true })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('row', { name: /Plano Planos E2E/ })).toHaveCount(0)

  await page.goto(`/clientes/${cliente}`)
  await page.getByRole('button', { name: 'Contratar assinatura' }).click()
  const contratar = page.getByRole('dialog', { name: 'Contratar assinatura' })
  await expect(contratar.locator('[aria-busy="true"]')).toHaveCount(0)
  await expect(contratar.getByRole('radio', { name: /Plano Planos E2E/ })).toHaveCount(0)
  await page.keyboard.press('Escape')

  await page.goto('/planos')
  await page.getByText('Mostrar inativos').click()
  await page.getByRole('button', { name: 'Editar Plano Planos E2E' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Reativar plano' }).click()
  await expect(page.getByText('Plano reativado', { exact: true })).toBeVisible()
})
