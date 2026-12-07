import { expect, test, type Page } from '@playwright/test'
import { SESSAO } from './ambiente'

function menu(page: Page) {
  return page.getByRole('navigation', { name: 'Menu' })
}

test.describe('ADMIN', () => {
  test.use({ storageState: SESSAO.admin })

  test('vê a recepção e a Gestão', async ({ page }) => {
    await page.goto('/agenda')
    await expect(menu(page).getByRole('link')).toHaveText([
      'Agenda',
      /^Pendências(\d+, \d+ pendentes?)?$/,
      'Clientes',
      'Assinaturas',
      'Relatórios',
      'Planos',
      'Cadastros',
      'Equipe',
    ])
    await expect(page.getByText('Admin · Atendente')).toBeVisible()
  })
})

test.describe('ATENDENTE', () => {
  test.use({ storageState: SESSAO.atendente })

  test('não vê a Gestão e não entra nos Cadastros', async ({ page }) => {
    await page.goto('/agenda')
    await expect(menu(page).getByRole('link')).toHaveText([
      'Agenda',
      /^Pendências(\d+, \d+ pendentes?)?$/,
      'Clientes',
      'Assinaturas',
      'Relatórios',
    ])
    await page.goto('/cadastros/unidades')
    await expect(page).toHaveURL(/\/agenda$/)
  })
})

test.describe('BARBEIRO', () => {
  test.use({ storageState: SESSAO.barbeiro })

  test('começa na minha agenda', async ({ page }) => {
    await page.goto('/')
    await expect(page).toHaveURL(/\/minha-agenda$/)
    await expect(menu(page).getByRole('link')).toHaveText(['Minha agenda', 'Meu faturamento'])
  })
})
