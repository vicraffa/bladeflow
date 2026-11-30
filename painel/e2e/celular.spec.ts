// Toda tela da leva funciona em 360 px sem rolagem horizontal (painel-v1.md).
import { expect, test, type Page } from '@playwright/test'
import { SESSAO } from './ambiente'

test.use({ viewport: { width: 360, height: 800 } })

async function semRolagemHorizontal(page: Page) {
  const larguras = await page.evaluate(() => ({
    conteudo: document.documentElement.scrollWidth,
    tela: window.innerWidth,
  }))
  expect(larguras.conteudo).toBeLessThanOrEqual(larguras.tela)
}

test('login e recuperação de senha', async ({ page }) => {
  await page.goto('/login')
  await expect(page.getByRole('heading', { name: 'Entrar no painel' })).toBeVisible()
  await semRolagemHorizontal(page)
  await page.goto('/recuperar-senha')
  await expect(page.getByRole('heading', { name: 'Recuperar senha' })).toBeVisible()
  await semRolagemHorizontal(page)
})

test.describe('com sessão', () => {
  test.use({ storageState: SESSAO.admin })

  for (const rota of [
    '/agenda',
    '/cadastros/unidades',
    '/cadastros/servicos',
    '/cadastros/barbeiros',
  ]) {
    test(`sem rolagem horizontal em ${rota}`, async ({ page }) => {
      await page.goto(rota)
      await expect(page.getByRole('button', { name: 'Abrir menu' })).toBeVisible()
      await page.waitForLoadState('networkidle')
      await semRolagemHorizontal(page)
    })
  }

  test('gaveta do menu e painel lateral em tela cheia', async ({ page }) => {
    await page.goto('/cadastros/unidades')
    await page.getByRole('button', { name: 'Abrir menu' }).click()
    await expect(page.getByRole('navigation', { name: 'Menu' })).toBeVisible()
    await page
      .getByRole('navigation', { name: 'Menu' })
      .getByRole('link', { name: 'Cadastros' })
      .click()
    await expect(page.getByRole('navigation', { name: 'Menu' })).toBeHidden()

    await page.getByRole('button', { name: 'Nova unidade' }).click()
    const painel = page.getByRole('dialog')
    await expect(painel).toBeVisible()
    const caixa = await painel.boundingBox()
    expect(caixa?.width).toBeCloseTo(360, 0)
    await semRolagemHorizontal(page)
  })

  test('detalhe do barbeiro', async ({ page }) => {
    await page.goto('/cadastros/barbeiros')
    await page
      .getByRole('link', { name: /Abrir Barbeiro Novo E2E/ })
      .first()
      .click()
    await expect(page.getByRole('heading', { name: 'Barbeiro Novo E2E' })).toBeVisible()
    await semRolagemHorizontal(page)
  })
})
