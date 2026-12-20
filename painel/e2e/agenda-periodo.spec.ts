// E2E das visões Semana e Mês da agenda: contagem por dia e barbeiro e o clique que abre o Dia,
// no desktop e no celular. Preparo pela API como ADMIN.
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

const BARBEIRO = 'Barbeiro Período E2E'
const CLIENTE = 'Cliente Período E2E'
const amanha = agoraEmSaoPaulo(1)
let unidade = 0
let barbeiro = 0

/** `Quinta-feira, 17 de dezembro`, como o painel escreve a data. */
function porExtenso(data: string) {
  const texto = new Intl.DateTimeFormat('pt-BR', {
    timeZone: 'UTC',
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(new Date(`${data}T12:00:00Z`))
  return texto.charAt(0).toUpperCase() + texto.slice(1)
}

test('prepara dois agendamentos amanhã com o mesmo barbeiro', async ({ page }) => {
  await page.goto('/agenda')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({ diaSemana: d, inicio: '06:00', fim: '22:00' }))
  unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Período E2E',
      endereco: 'Rua do Período, 1',
      telefone: '1133337777',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Período E2E',
      duracaoMinutos: 30,
      precoReferencia: '40.00',
    })
  ).id
  barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: BARBEIRO,
      telefone: '11977770029',
      unidadeId: unidade,
    })
  ).id
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
    { servicoId: servico, preco: '40.00' },
  ])
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
  const cliente = (
    await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
      nome: CLIENTE,
      telefone: '11988880101',
    })
  ).cliente.id
  for (const hora of ['10:00', '14:00']) {
    await api(page, 'POST', '/v1/agendamentos', {
      unidadeId: unidade,
      servicoIds: [servico],
      barbeiroId: barbeiro,
      clienteId: cliente,
      inicio: `${amanha.data}T${hora}:00-03:00`,
    })
  }
})

test('semana: contagem do barbeiro no dia e o clique abre o Dia', async ({ page }) => {
  await page.goto(`/agenda?unidade=${unidade}&data=${amanha.data}`)
  await page
    .getByRole('group', { name: 'Visão da agenda' })
    .getByRole('button', { name: 'Semana' })
    .click()
  await expect(page).toHaveURL(/visao=semana/)
  const celula = page.getByRole('button', {
    name: `Abrir ${porExtenso(amanha.data)} de ${BARBEIRO}: 2 agendamentos`,
  })
  await expect(celula).toHaveText('2')
  await celula.click()
  await expect(page).not.toHaveURL(/visao=/)
  await expect(page).toHaveURL(new RegExp(`data=${amanha.data}`))
  await expect(page.getByRole('heading', { name: porExtenso(amanha.data) })).toBeVisible()
  await expect(page.getByRole('button', { name: new RegExp(CLIENTE) })).toHaveCount(2)
})

test('mês: o dia mostra o total e o barbeiro; as setas andam um mês', async ({ page }) => {
  await page.goto(`/agenda?visao=mes&unidade=${unidade}&data=${amanha.data}`)
  const dia = page.getByRole('button', {
    name: `Abrir ${porExtenso(amanha.data)}: 2 agendamentos`,
  })
  await expect(dia).toContainText(BARBEIRO)
  await page.getByRole('button', { name: 'Próximo mês' }).click()
  await expect(dia).toBeHidden()
  await page.getByRole('button', { name: 'Mês anterior' }).click()
  await dia.click()
  await expect(page.getByRole('heading', { name: porExtenso(amanha.data) })).toBeVisible()
})

test('celular: semana em lista e o toque abre o dia do barbeiro', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 })
  await page.goto(`/agenda?unidade=${unidade}&data=${amanha.data}`)
  await page
    .getByRole('group', { name: 'Visão da agenda' })
    .getByRole('button', { name: 'Semana' })
    .click()
  const dia = page.getByRole('button', {
    name: `Abrir ${porExtenso(amanha.data)}: 2 agendamentos`,
  })
  await expect(dia).toContainText(`${BARBEIRO} 2`)
  await dia.click()
  await expect(page.getByRole('tab', { name: BARBEIRO, selected: true })).toBeVisible()
  await expect(page.getByRole('button', { name: new RegExp(CLIENTE) })).toHaveCount(2)
})
