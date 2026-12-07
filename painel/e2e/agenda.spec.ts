// E2E da agenda (painel PR 1): novo agendamento com cadastro rápido do cliente, encaixe num
// horário que já começou, concluir e cancelar. O cadastro é preparado pela API (relógio real).
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api, hora } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

const CLIENTE = { nome: 'Cliente Agenda E2E', telefone: '(11) 98888-0001' }
const BARBEIRO = 'Barbeiro Agenda E2E'

let unidade = 0
const hoje = agoraEmSaoPaulo()
const amanha = agoraEmSaoPaulo(1)

test('prepara unidade, serviço e barbeiro com jornada o dia todo', async ({ page }) => {
  await page.goto('/agenda')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({ diaSemana: d, inicio: '00:00', fim: '23:45' }))
  unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Agenda E2E',
      endereco: 'Rua da Agenda, 1',
      telefone: '1133334444',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Agenda E2E',
      duracaoMinutos: 30,
      precoReferencia: '40.00',
    })
  ).id
  const barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: BARBEIRO,
      telefone: '11977770009',
      unidadeId: unidade,
    })
  ).id
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
    { servicoId: servico, preco: '40.00' },
  ])
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
})

test('novo agendamento para amanhã com cadastro rápido do cliente', async ({ page }) => {
  await page.goto(`/agenda?unidade=${unidade}&data=${amanha.data}`)
  await expect(page.getByText(`Jornada 00:00–23:45`)).toBeVisible()
  await page.getByRole('button', { name: 'Novo agendamento' }).first().click()
  const painel = page.getByRole('dialog')
  await painel.getByRole('button', { name: 'Cadastrar cliente' }).click()
  await painel.getByLabel('Nome').fill(CLIENTE.nome)
  await painel.getByLabel('Telefone').fill(CLIENTE.telefone)
  await painel.getByRole('button', { name: 'Cadastrar e usar' }).click()
  await expect(painel.getByText(CLIENTE.nome)).toBeVisible()
  await painel.getByLabel('Corte Agenda E2E · 30 min').check()
  await painel.getByRole('radio', { name: new RegExp(BARBEIRO) }).click()
  await painel.getByLabel('Data').fill(amanha.data)
  await painel.getByRole('radio', { name: '10:00' }).click()
  await expect(painel.getByText(/10:00–10:30 · Barbeiro Agenda E2E/)).toBeVisible()
  await painel.getByRole('button', { name: 'Confirmar agendamento' }).click()
  await expect(page.getByText('Agendamento criado')).toBeVisible()
  await expect(painel).toBeHidden()
  await expect(page.getByRole('button', { name: new RegExp(`${CLIENTE.nome}`) })).toBeVisible()
})

test('encaixe num horário que já começou e concluir pelo detalhe', async ({ page }) => {
  test.skip(hoje.minutos < 45, 'Perto da meia-noite não há horário passado no dia.')
  // Já começou e ainda cabe no funcionamento (fecha 23:45; o corte tem 30 min).
  const inicio = hora(Math.min(Math.floor(hoje.minutos / 15) * 15 - 15, 23 * 60 + 15))
  await page.goto(`/agenda?unidade=${unidade}`)
  await page.getByRole('button', { name: 'Encaixe' }).click()
  const painel = page.getByRole('dialog')
  await painel.getByLabel('Buscar cliente').fill('Cliente Agenda')
  await painel.getByRole('button', { name: new RegExp(CLIENTE.nome) }).click()
  await painel.getByLabel('Corte Agenda E2E · 30 min').check()
  await painel.getByRole('radio', { name: new RegExp(BARBEIRO) }).click()
  await painel.getByRole('radio', { name: inicio }).click()
  await painel.getByRole('button', { name: 'Confirmar agendamento' }).click()
  await expect(page.getByText('Agendamento criado')).toBeVisible()

  await page.getByRole('button', { name: new RegExp(`^${inicio}–.*${CLIENTE.nome}`) }).click()
  await expect(page).toHaveURL(/\/agenda\/\d+/)
  const detalhe = page.getByRole('dialog')
  await detalhe.getByRole('button', { name: 'Concluir' }).click()
  await expect(page.getByText('Atendimento concluído')).toBeVisible()
  await expect(detalhe.getByText('Concluído').first()).toBeVisible()
  await expect(detalhe.getByRole('button', { name: 'Cancelar agendamento' })).toBeHidden()
})

test('cancelar pelo cliente com aviso de crédito', async ({ page }) => {
  await page.goto(`/agenda?unidade=${unidade}&data=${amanha.data}`)
  await page.getByRole('button', { name: new RegExp(CLIENTE.nome) }).click()
  const detalhe = page.getByRole('dialog')
  await expect(detalhe.getByRole('button', { name: 'Concluir' })).toBeDisabled()
  await detalhe.getByRole('button', { name: 'Cancelar agendamento' }).click()
  const dialogo = page.getByRole('dialog', { name: 'Cancelar agendamento' })
  await expect(dialogo.getByText(/Sem crédito da assinatura/)).toBeVisible()
  await dialogo.getByRole('button', { name: 'Cancelar agendamento' }).click()
  await expect(page.getByText('Agendamento cancelado')).toBeVisible()
})

test('celular: novo agendamento em passos e encaixe pelo botão flutuante', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 })
  await page.goto(`/agenda?unidade=${unidade}&data=${amanha.data}`)
  await page.getByRole('button', { name: 'Novo', exact: true }).click()
  const painel = page.getByRole('dialog')
  await expect(painel.getByText('Passo 1 de 5')).toBeVisible()
  await expect(painel.getByRole('button', { name: 'Continuar' })).toBeDisabled()
  await painel.getByLabel('Buscar cliente').fill('Cliente Agenda')
  await painel.getByRole('button', { name: new RegExp(CLIENTE.nome) }).click()
  await painel.getByRole('button', { name: 'Continuar' }).click()
  await expect(painel.getByText('Passo 2 de 5')).toBeVisible()
  await expect(painel.getByLabel('Buscar cliente')).toBeHidden()
  await painel.getByLabel('Corte Agenda E2E · 30 min').check()
  await painel.getByRole('button', { name: 'Continuar' }).click()
  await painel.getByRole('radio', { name: new RegExp(BARBEIRO) }).click()
  await painel.getByRole('button', { name: 'Continuar' }).click()
  await painel.getByRole('radio', { name: '15:00' }).click()
  await painel.getByRole('button', { name: 'Continuar' }).click()
  await expect(painel.getByText('Passo 5 de 5')).toBeVisible()
  await painel.getByRole('button', { name: 'Voltar' }).click()
  await expect(painel.getByText('Passo 4 de 5')).toBeVisible()
  await painel.getByRole('button', { name: 'Continuar' }).click()
  await painel.getByRole('button', { name: 'Confirmar agendamento' }).click()
  await expect(page.getByText('Agendamento criado')).toBeVisible()

  await page.getByRole('button', { name: 'Encaixe', exact: true }).click()
  await expect(page.getByRole('dialog').getByRole('heading', { name: 'Encaixe' })).toBeVisible()
})
