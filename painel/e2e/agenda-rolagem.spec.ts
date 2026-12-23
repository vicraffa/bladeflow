// E2E da rolagem da agenda (Tarefa G, parte A): a página não rola; só a área da agenda rola.
// A unidade é criada aqui, com funcionamento e jornada o dia todo, para a grade ficar mais alta
// que a tela. Os tamanhos são 1440x900 (Dia, Semana, Mês) e 360x740 (Dia no celular).
import { expect, test, type Page } from '@playwright/test'
import { agoraEmSaoPaulo, api } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

const BARBEIRO = 'Barbeiro Rolagem E2E'
const hoje = agoraEmSaoPaulo()

let unidade = 0

async function paginaNaoRola(page: Page) {
  const alturaDoDocumento = await page.evaluate(() => document.documentElement.scrollHeight)
  const alturaDaJanela = await page.evaluate(() => window.innerHeight)
  expect(alturaDoDocumento).toBeLessThanOrEqual(alturaDaJanela + 1)
}

test('prepara unidade, serviço e barbeiro com jornada o dia todo', async ({ page }) => {
  await page.goto('/agenda')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({ diaSemana: d, inicio: '00:00', fim: '23:45' }))
  unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Rolagem E2E',
      endereco: 'Rua da Rolagem, 1',
      telefone: '1133335555',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Rolagem E2E',
      duracaoMinutos: 30,
      precoReferencia: '40.00',
    })
  ).id
  const barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: BARBEIRO,
      telefone: '11977770011',
      unidadeId: unidade,
    })
  ).id
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
    { servicoId: servico, preco: '40.00' },
  ])
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
})

test('Dia no desktop: a página não rola e a grade rola com o nome do barbeiro fixo', async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 })
  await page.goto(`/agenda?unidade=${unidade}&data=${hoje.data}`)
  const grade = page.getByRole('region', { name: 'Barbeiros' })
  await expect(grade).toBeVisible()
  await paginaNaoRola(page)

  const podeRolar = await grade.evaluate((el) => el.scrollHeight > el.clientHeight)
  expect(podeRolar).toBe(true)
  await grade.evaluate((el) => {
    el.scrollTop = el.scrollHeight
  })
  await expect(grade.getByText('23:00', { exact: true })).toBeInViewport()
  await expect(grade.getByText(BARBEIRO, { exact: true })).toBeInViewport()
  await paginaNaoRola(page)
})

test('Semana e Mês no desktop: a página não rola', async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 })
  await page.goto(`/agenda?unidade=${unidade}&data=${hoje.data}`)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()

  await page.getByRole('button', { name: 'Semana', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Semana', exact: true })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await paginaNaoRola(page)

  await page.getByRole('button', { name: 'Mês', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Mês', exact: true })).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await paginaNaoRola(page)
})

test('Dia no celular (360x740): a página não rola', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 })
  await page.goto(`/agenda?unidade=${unidade}&data=${hoje.data}`)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Dia', exact: true })).toBeVisible()
  await paginaNaoRola(page)
})
