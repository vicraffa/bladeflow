// E2E da Equipe (P27, ADR-0030): o ADMIN cria um usuário, muda os perfis, desativa e reativa; a
// própria conta não se desativa; a atendente não entra na tela.
import { expect, test } from '@playwright/test'
import { SESSAO } from './ambiente'

test.describe.configure({ mode: 'serial' })

const NOME = `Equipe E2E ${Date.now() % 100000}`
const TELEFONE = `1197${String(Date.now()).slice(-7)}`

test.describe('ADMIN', () => {
  test.use({ storageState: SESSAO.admin })

  test('cria, muda perfis, desativa e reativa', async ({ page }) => {
    await page.goto('/equipe')
    await expect(page.getByRole('heading', { level: 1, name: 'Equipe' })).toBeVisible()

    await page.getByRole('button', { name: 'Novo usuário' }).click()
    const novo = page.getByRole('dialog', { name: 'Novo usuário' })
    await novo.getByRole('button', { name: 'Salvar' }).click()
    await expect(novo.getByText('Informe o nome (até 120 caracteres).')).toBeVisible()
    await novo.getByLabel('Nome').fill(NOME)
    await novo.getByLabel('Telefone').fill(TELEFONE)
    await novo.getByRole('button', { name: 'Salvar' }).click()
    await expect(novo).toBeHidden()

    const linha = page.getByRole('row', { name: new RegExp(NOME) })
    await expect(linha).toContainText('Atendente')
    await expect(linha).toContainText('Aguardando primeiro acesso')

    await expect(page.locator('[data-sonner-toast]')).toHaveCount(0, { timeout: 10_000 })
    await linha.getByRole('button', { name: `Editar ${NOME}` }).click()
    const edicao = page.getByRole('dialog', { name: NOME })
    await edicao.getByLabel('Admin').check()
    await edicao.getByRole('button', { name: 'Salvar' }).click()
    await expect(edicao).toBeHidden()
    await expect(linha).toContainText('Admin')

    await expect(page.locator('[data-sonner-toast]')).toHaveCount(0, { timeout: 10_000 })
    await linha.getByRole('button', { name: `Editar ${NOME}` }).click()
    await edicao.getByRole('button', { name: 'Desativar' }).click()
    await edicao.getByRole('button', { name: 'Confirmar desativação' }).click()
    await expect(edicao.getByText('Desativado', { exact: true })).toBeVisible()
    await edicao.getByRole('button', { name: 'Cancelar' }).click()
    await expect(linha).toBeHidden()

    await page.getByLabel('Mostrar desativados').check()
    await expect(linha).toContainText('Desativado')
    await expect(page.locator('[data-sonner-toast]')).toHaveCount(0, { timeout: 10_000 })
    await linha.getByRole('button', { name: `Editar ${NOME}` }).click()
    await edicao.getByRole('button', { name: 'Reativar' }).click()
    await expect(edicao.getByText('Aguardando primeiro acesso', { exact: true })).toBeVisible()
  })

  test('sem seletor de unidade no topo', async ({ page }) => {
    await page.goto('/equipe')
    await expect(page.getByRole('heading', { level: 1, name: 'Equipe' })).toBeVisible()
    await expect(page.getByRole('combobox', { name: /unidade/i })).toHaveCount(0)
  })

  test('a própria conta não se desativa nem tira o Admin', async ({ page }) => {
    await page.goto('/equipe')
    const propria = page.getByRole('row', { name: /\(você\)/ })
    await propria.getByRole('button', { name: /^Editar/ }).click()
    const painel = page.getByRole('dialog')
    await expect(painel.getByLabel('Admin')).toBeDisabled()
    await expect(painel.getByText('Você não pode desativar a sua própria conta.')).toBeVisible()
    await expect(painel.getByRole('button', { name: 'Desativar' })).toHaveCount(0)
  })
})

test.describe('ATENDENTE', () => {
  test.use({ storageState: SESSAO.atendente })

  test('não entra na Equipe', async ({ page }) => {
    await page.goto('/equipe')
    await expect(page).toHaveURL(/\/agenda$/)
  })
})
