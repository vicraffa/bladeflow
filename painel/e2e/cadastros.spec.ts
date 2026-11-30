import { expect, test, type Page } from '@playwright/test'
import { SESSAO, usuarios } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

function painel(page: Page) {
  return page.getByRole('dialog')
}

test('cria unidade com funcionamento', async ({ page }) => {
  await page.goto('/cadastros/unidades')
  await page.getByRole('button', { name: 'Nova unidade' }).click()
  await painel(page).getByLabel('Nome').fill('Unidade E2E')
  await painel(page).getByLabel('Endereço').fill('Rua do Teste, 10')
  await painel(page).getByLabel('Telefone').fill('(11) 3333-4444')
  await painel(page).getByRole('button', { name: 'Adicionar intervalo: Segunda' }).click()
  await painel(page).getByRole('button', { name: 'Adicionar intervalo: Sábado' }).click()
  await painel(page).getByLabel('Sábado, Fim 1').fill('14:00')
  await painel(page).getByRole('button', { name: 'Salvar' }).click()
  await expect(page.getByText('Unidade salva')).toBeVisible()
  // Criada, o painel continua aberto na edição para as exceções.
  await expect(painel(page).getByRole('heading', { name: 'Editar unidade' })).toBeVisible()
  await painel(page).getByRole('button', { name: 'Cancelar' }).click()

  // A semana gravada volta ao reabrir (a edição lê o detalhe da unidade).
  await page.getByRole('button', { name: 'Editar Unidade E2E' }).click()
  await expect(painel(page).getByLabel('Segunda, Início 1')).toHaveValue('09:00')
  await expect(painel(page).getByLabel('Sábado, Fim 1')).toHaveValue('14:00')
  await painel(page).getByRole('button', { name: 'Cancelar' }).click()
})

test('a lista mostra o resumo do funcionamento', async ({ page }) => {
  test.fail(
    true,
    'Bug da API: GET /v1/unidades devolve funcionamento vazio (o detalhe devolve certo).',
  )
  await page.goto('/cadastros/unidades')
  await expect(page.getByRole('row', { name: /Unidade E2E/ })).toContainText(
    'Seg 09:00–18:00 · Sáb 09:00–14:00',
    { timeout: 2_000 },
  )
})

test('cria serviço', async ({ page }) => {
  await page.goto('/cadastros/servicos')
  await page.getByRole('button', { name: 'Novo serviço' }).click()
  await painel(page).getByLabel('Nome').fill('Corte E2E')
  await painel(page).getByLabel('Duração').selectOption('30')
  await painel(page).getByLabel('Preço de referência (R$)').fill('45,00')
  await painel(page).getByRole('button', { name: 'Salvar' }).click()
  await expect(page.getByText('Serviço salvo')).toBeVisible()
  await expect(page.getByRole('row', { name: /Corte E2E/ })).toContainText('R$ 45,00')
})

test('cria barbeiro com serviço e jornada', async ({ page }) => {
  await page.goto('/cadastros/barbeiros')
  await page.getByRole('button', { name: 'Novo barbeiro' }).click()
  await painel(page).getByLabel('Nome').fill('Barbeiro Novo E2E')
  await painel(page).getByLabel('Telefone').fill('(11) 97777-0005')
  await painel(page).getByLabel('Unidade').selectOption({ label: 'Unidade E2E' })
  await painel(page).getByRole('button', { name: 'Cadastrar barbeiro' }).click()
  await expect(painel(page).getByText('Conta criada sem senha')).toBeVisible()
  await painel(page).getByRole('link', { name: 'Abrir cadastro do barbeiro' }).click()

  await expect(page.getByRole('heading', { name: 'Barbeiro Novo E2E' })).toBeVisible()
  await page.getByRole('checkbox', { name: /Corte E2E/ }).click()
  await expect(page.getByLabel('Preço de Corte E2E (R$)')).toHaveValue('45,00')
  await page.getByLabel('Preço de Corte E2E (R$)').fill('50,00')
  await page.getByRole('button', { name: 'Salvar serviços' }).click()
  await expect(page.getByText('Serviços salvos')).toBeVisible()

  await page.getByRole('button', { name: 'Adicionar intervalo: Terça' }).click()
  await page.getByRole('button', { name: 'Salvar jornada' }).click()
  await expect(page.getByText('Jornada salva')).toBeVisible()

  await page.goto('/cadastros/barbeiros')
  await expect(page.getByRole('row', { name: /Barbeiro Novo E2E/ })).toContainText('Corte E2E')
})

test('telefone que já tem conta mostra o aviso', async ({ page }) => {
  await page.goto('/cadastros/barbeiros')
  await page.getByRole('button', { name: 'Novo barbeiro' }).click()
  await painel(page).getByLabel('Nome').fill('Qualquer nome')
  await painel(page).getByLabel('Telefone').fill(usuarios.cliente.telefone)
  await painel(page).getByLabel('Unidade').selectOption({ label: 'Unidade E2E' })
  await painel(page).getByRole('button', { name: 'Cadastrar barbeiro' }).click()
  await expect(painel(page).getByText('Este telefone já tinha conta')).toBeVisible()
})

test('erro da API aparece no campo', async ({ page }) => {
  await page.goto('/cadastros/unidades')
  await page.getByRole('button', { name: 'Nova unidade' }).click()
  await painel(page).getByLabel('Nome').fill('Unidade com telefone ruim')
  await painel(page).getByLabel('Endereço').fill('Rua X')
  // Passa no filtro do painel (dígitos), mas a API recusa: DDD inválido.
  await painel(page).getByLabel('Telefone').fill('(00) 3333-4444')
  await painel(page).getByRole('button', { name: 'Salvar' }).click()
  await expect(painel(page).getByText(/Informe um telefone do Brasil com DDD/)).toBeVisible()
})
