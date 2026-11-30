import { expect, test, type Page } from '@playwright/test'
import { SENHA, SESSAO, usuarios } from './ambiente'

async function entrar(page: Page) {
  await page.goto('/login')
  await page.getByLabel('Telefone').fill(usuarios.admin.telefone)
  await page.getByLabel('Senha').fill(SENHA)
  await page.getByRole('button', { name: 'Entrar' }).click()
  await expect(page).toHaveURL(/\/agenda$/)
}

test('login e logout', async ({ page, context }) => {
  await entrar(page)
  const nomes = (await context.cookies()).map((c) => c.name).sort()
  expect(nomes).toEqual(expect.arrayContaining(['bf_acesso', 'bf_renovacao']))
  await expect(page.getByRole('heading', { name: 'Agenda' })).toBeVisible()

  await page.getByRole('button', { name: 'Sair' }).click()
  await expect(page).toHaveURL(/\/login$/)
  await page.goto('/cadastros/unidades')
  await expect(page).toHaveURL(/\/login$/)
})

test('o acesso vence e a renovação acontece sem a pessoa perceber', async ({ page, context }) => {
  test.fail(
    true,
    'Bug da API: as respostas autenticadas apagam o XSRF-TOKEN, e a renovação (que exige o cabeçalho) responde 403.',
  )
  await entrar(page)
  // Simula o fim dos 15 minutos do cookie de acesso.
  await context.clearCookies({ name: 'bf_acesso' })
  const renovacao = page.waitForResponse(
    (r) => r.url().endsWith('/v1/auth/renovacao') && r.request().method() === 'POST',
  )
  await page.goto('/cadastros/unidades')
  expect((await renovacao).status()).toBe(204)
  await expect(page.getByRole('button', { name: 'Nova unidade' })).toBeVisible()
  await expect(page).toHaveURL(/\/cadastros\/unidades$/)
  expect((await context.cookies()).some((c) => c.name === 'bf_acesso')).toBe(true)
})

test.describe('CSRF', () => {
  test.use({ storageState: SESSAO.admin })

  test('XSRF-TOKEN continua no navegador depois de uma requisição autenticada', async ({
    page,
    context,
  }) => {
    test.fail(true, 'Bug da API: respostas autenticadas apagam o XSRF-TOKEN (Set-Cookie vencido).')
    await page.goto('/agenda')
    await expect(page.getByRole('heading', { name: 'Agenda' })).toBeVisible()
    expect((await context.cookies()).some((c) => c.name === 'XSRF-TOKEN' && c.value !== '')).toBe(
      true,
    )
  })

  test('POST sem X-XSRF-TOKEN é recusado; com o cabeçalho passa', async ({ page, context }) => {
    test.fail(true, 'Bug da API: POST com cookie de sessão e sem X-XSRF-TOKEN é aceito (201).')
    await page.goto('/agenda')
    const corpo = { nome: 'Serviço CSRF', duracaoMinutos: 15, precoReferencia: '10.00' }
    const sem = await page.request.post('/v1/servicos', { data: corpo })
    expect(sem.status()).toBe(403)
    expect((await sem.json()).codigo).toBe('SEM_PERMISSAO')

    const xsrf = (await context.cookies()).find((c) => c.name === 'XSRF-TOKEN')?.value ?? ''
    const com = await page.request.post('/v1/servicos', {
      data: corpo,
      headers: { 'X-XSRF-TOKEN': xsrf },
    })
    expect(com.status()).toBe(201)
  })
})
