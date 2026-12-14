// E2E da Conta (P40): troca de senha com a senha atual errada e depois certa; a sessão atual
// continua, a outra sessão da mesma conta cai e o login passa a pedir a senha nova; sair.
// Usa uma conta própria para não derrubar as sessões guardadas pelo preparo.
import { expect, test, type Browser, type Page } from '@playwright/test'
import { criarUsuarioComPerfil, SENHA } from './ambiente'

test.describe.configure({ mode: 'serial' })

const conta = { nome: 'Conta E2E', telefone: '11900000005', e164: '+5511900000005' }
const NOVA = 'senha-nova-do-e2e'

async function entrar(browser: Browser, senha: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage()
  await page.goto('/login')
  await page.getByLabel('Telefone').fill(conta.telefone)
  await page.getByLabel('Senha').fill(senha)
  await page.getByRole('button', { name: 'Entrar' }).click()
  await expect(page).toHaveURL(/\/agenda$/)
  return page
}

test.beforeAll(() => criarUsuarioComPerfil(conta, 'ATENDENTE'))

test('troca a senha: esta sessão continua e a outra cai', async ({ browser }) => {
  const outra = await entrar(browser, SENHA)
  const page = await entrar(browser, SENHA)

  await page.goto('/conta')
  await expect(page.getByRole('heading', { level: 1, name: 'Conta' })).toBeVisible()
  const dados = page.getByRole('region', { name: 'Seus dados' })
  await expect(dados).toContainText(conta.nome)
  await expect(dados).toContainText('(11) 90000-0005')
  await expect(dados).toContainText('Atendente')
  await expect(page.getByLabel('Unidade')).toHaveCount(0)

  await page.getByLabel('Senha atual').fill('senha-errada-1')
  await page.getByLabel('Nova senha', { exact: true }).fill(NOVA)
  await page.getByLabel('Repita a nova senha').fill(NOVA)
  await page.getByRole('button', { name: 'Trocar senha' }).click()
  await expect(page.getByText('A senha atual não confere.')).toBeVisible()

  await page.getByLabel('Senha atual').fill(SENHA)
  await page.getByRole('button', { name: 'Trocar senha' }).click()
  await expect(page.getByText('Senha trocada')).toBeVisible()
  await expect(page.getByLabel('Senha atual')).toHaveValue('')

  // Simula o fim dos 15 minutos do acesso: a renovação desta sessão passa, a da outra não.
  await page.context().clearCookies({ name: 'bf_acesso' })
  await page.goto('/conta')
  await expect(page.getByRole('region', { name: 'Seus dados' })).toContainText(conta.nome)

  await outra.context().clearCookies({ name: 'bf_acesso' })
  await outra.goto('/agenda')
  await expect(outra).toHaveURL(/\/login$/)

  await outra.getByLabel('Telefone').fill(conta.telefone)
  await outra.getByLabel('Senha').fill(SENHA)
  await outra.getByRole('button', { name: 'Entrar' }).click()
  await expect(outra.getByText('Telefone ou senha incorretos.')).toBeVisible()
  await outra.getByLabel('Senha').fill(NOVA)
  await outra.getByRole('button', { name: 'Entrar' }).click()
  await expect(outra).toHaveURL(/\/agenda$/)
})

test('sair pela conta volta ao login', async ({ browser }) => {
  const page = await entrar(browser, NOVA)
  await page.goto('/conta')
  await page.getByRole('region', { name: 'Sair' }).getByRole('button', { name: 'Sair' }).click()
  await expect(page).toHaveURL(/\/login$/)
  await page.goto('/conta')
  await expect(page).toHaveURL(/\/login$/)
})
