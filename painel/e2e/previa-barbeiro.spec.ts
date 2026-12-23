// E2E da prévia nas mudanças de barbeiro com agenda futura (P12, P36): inativar com agendamento
// futuro mostra a lista e redistribui; bloquear sem agendamento no período aplica direto. O
// cadastro e o agendamento são preparados pela API (relógio real).
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

const semanaToda = [1, 2, 3, 4, 5, 6, 7]
let unidade = 0

test('inativar barbeiro com agendamento futuro mostra a prévia e redistribui', async ({ page }) => {
  await page.goto('/agenda')
  unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Prévia E2E',
      endereco: 'Rua da Prévia, 1',
      telefone: '1133336666',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  await api(
    page,
    'PUT',
    `/v1/unidades/${unidade}/funcionamento`,
    semanaToda.map((d) => ({ diaSemana: d, inicio: '00:00', fim: '23:45' })),
  )
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Prévia E2E',
      duracaoMinutos: 30,
      precoReferencia: '45.00',
    })
  ).id
  const barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: 'Barbeiro Prévia E2E',
      telefone: '(11) 97777-0101',
      unidadeId: unidade,
    })
  ).id
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
    { servicoId: servico, preco: '45.00' },
  ])
  await api(
    page,
    'PUT',
    `/v1/barbeiros/${barbeiro}/jornada`,
    semanaToda.map((d) => ({ diaSemana: d, inicio: '08:00', fim: '20:00' })),
  )
  const cliente = (
    await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
      nome: 'Cliente Prévia E2E',
      telefone: '(11) 97777-0102',
    })
  ).cliente.id
  const amanha = agoraEmSaoPaulo(1).data
  const agendamento = (
    await api<{ id: number }>(page, 'POST', '/v1/agendamentos', {
      unidadeId: unidade,
      clienteId: cliente,
      barbeiroId: barbeiro,
      servicoIds: [servico],
      inicio: `${amanha}T10:00:00-03:00`,
    })
  ).id

  await page.goto(`/cadastros/barbeiros/${barbeiro}`)
  await page.getByRole('button', { name: 'Inativar barbeiro' }).click()
  const dialogo = page.getByRole('dialog')
  await expect(dialogo.getByText('1 agendamento futuro será afetado.')).toBeVisible()
  await expect(dialogo.getByText('Cliente Prévia E2E')).toBeVisible()
  await dialogo.getByRole('button', { name: 'Confirmar e inativar' }).click()
  await expect(page.getByText('Barbeiro inativado')).toBeVisible()

  const depois = await api<{ barbeiroId?: number | null }>(
    page,
    'GET',
    `/v1/agendamentos/${agendamento}`,
  )
  expect(depois.barbeiroId ?? null).not.toBe(barbeiro)
})

test('bloqueio sem agendamentos no período aplica direto', async ({ page }) => {
  test.skip(unidade === 0, 'Depende da unidade criada no teste anterior.')
  await page.goto('/agenda')
  const barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: 'Barbeiro Bloqueio E2E',
      telefone: '(11) 97777-0103',
      unidadeId: unidade,
    })
  ).id
  const emDezDias = agoraEmSaoPaulo(10).data

  await page.goto(`/cadastros/barbeiros/${barbeiro}`)
  await page.getByLabel('Data de início').fill(emDezDias)
  await page.getByLabel('Hora de início').fill('09:00')
  await page.getByLabel('Data de fim').fill(emDezDias)
  await page.getByLabel('Hora de fim').fill('10:00')
  await page.getByLabel('Motivo').fill('Teste')
  await page.getByRole('button', { name: 'Adicionar bloqueio' }).click()

  await expect(page.getByText('Bloqueio criado')).toBeVisible()
  await expect(page.getByRole('dialog')).toHaveCount(0)
})
