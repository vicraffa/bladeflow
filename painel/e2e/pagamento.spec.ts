// E2E do pagamento e das pendências (painel PR 2): atendimento concluído aparece em "Sem pagamento",
// registrar com gorjeta pela pendência, corrigir e anular pelo detalhe, e registrar de novo com
// desconto. O cadastro e o atendimento são preparados pela API (relógio real).
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api, hora } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

const hoje = agoraEmSaoPaulo()
let unidade = 0
let agendamento = 0

test('prepara um atendimento concluído com valor devido', async ({ page }) => {
  test.skip(hoje.minutos < 45, 'Perto da meia-noite não há horário passado no dia.')
  await page.goto('/agenda')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({ diaSemana: d, inicio: '00:00', fim: '23:45' }))
  unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Pagamento E2E',
      endereco: 'Rua do Caixa, 1',
      telefone: '1133335555',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Pagamento E2E',
      duracaoMinutos: 30,
      precoReferencia: '40.00',
    })
  ).id
  const barbeiro = (
    await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
      nome: 'Barbeiro Pagamento E2E',
      telefone: '11977770019',
      unidadeId: unidade,
    })
  ).id
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
    { servicoId: servico, preco: '40.00' },
  ])
  await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
  const cliente = (
    await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
      nome: 'Cliente Pagamento E2E',
      telefone: '11988880019',
    })
  ).cliente.id
  // Já começou e cabe no funcionamento (fecha 23:45; o corte tem 30 min).
  const inicio = hora(Math.min(Math.floor(hoje.minutos / 15) * 15 - 15, 23 * 60 + 15))
  agendamento = (
    await api<{ id: number }>(page, 'POST', '/v1/agendamentos', {
      unidadeId: unidade,
      clienteId: cliente,
      barbeiroId: barbeiro,
      servicoIds: [servico],
      inicio: `${hoje.data}T${inicio}:00-03:00`,
      encaixe: true,
      confirmoEncaixe: true,
    })
  ).id
  await api(page, 'PATCH', `/v1/agendamentos/${agendamento}/status`, { status: 'CONCLUIDO' })
})

test('pendência sem pagamento: contador no menu e registrar com gorjeta no Pix', async ({
  page,
}) => {
  test.skip(agendamento === 0, 'Sem atendimento preparado.')
  await page.goto(`/pendencias?unidade=${unidade}`)
  await expect(page.getByRole('link', { name: /^Pendências\s*, 1 pendente$/ })).toBeVisible()
  await expect(page.getByRole('tab', { name: /Sem pagamento/ })).toHaveAttribute(
    'aria-selected',
    'true',
  )
  await expect(page.getByText(/A receber\s*R\$\s40,00/)).toBeVisible()
  await page
    .getByRole('row', { name: /Cliente Pagamento E2E/ })
    .getByRole('button')
    .click()

  const dialogo = page.getByRole('dialog', { name: 'Registrar pagamento' })
  await dialogo.getByRole('radio', { name: 'Pix' }).click()
  await dialogo.getByLabel('Gorjeta (opcional)').fill('5')
  await dialogo.getByRole('button', { name: /Registrar R\$\s45,00 no Pix/ }).click()
  await expect(page.getByText('Pagamento registrado', { exact: true })).toBeVisible()
  await expect(page.getByText('Nenhum atendimento sem pagamento.')).toBeVisible()
  await expect(page.getByRole('link', { name: /^Pendências\s*, 1 pendente$/ })).toBeHidden()
})

test('detalhe: corrigir a forma com motivo, anular e registrar de novo com desconto', async ({
  page,
}) => {
  test.skip(agendamento === 0, 'Sem atendimento preparado.')
  await page.goto(`/agenda/${agendamento}?unidade=${unidade}`)
  const detalhe = page.getByRole('dialog')
  await expect(detalhe.getByText(/Pago no Pix · R\$\s40,00 \+ R\$\s5,00 de gorjeta/)).toBeVisible()

  await detalhe.getByRole('button', { name: 'Corrigir', exact: true }).click()
  const correcao = page.getByRole('dialog', { name: 'Corrigir pagamento' })
  await correcao.getByRole('radio', { name: 'Cartão' }).click()
  await expect(correcao.getByRole('button', { name: 'Salvar correção' })).toBeDisabled()
  await correcao.getByLabel('Motivo da correção').fill('Cliente pagou no cartão')
  await correcao.getByRole('button', { name: 'Salvar correção' }).click()
  await expect(page.getByText('Pagamento corrigido', { exact: true })).toBeVisible()
  await expect(detalhe.getByText(/Pago no Cartão/)).toBeVisible()
  await expect(detalhe.getByText(/Pagamento corrigido por .*Cliente pagou no cartão/)).toBeVisible()

  await detalhe.getByRole('button', { name: 'Anular', exact: true }).click()
  const anulacao = page.getByRole('dialog', { name: 'Anular pagamento' })
  await anulacao.getByLabel('Motivo da anulação').fill('Lançado no atendimento errado')
  await anulacao.getByRole('button', { name: 'Anular pagamento' }).click()
  await expect(page.getByText('Pagamento anulado', { exact: true })).toBeVisible()
  await expect(detalhe.getByText(/Anulado: Cartão/)).toBeVisible()

  await detalhe.getByRole('button', { name: 'Registrar pagamento' }).click()
  const registro = page.getByRole('dialog', { name: 'Registrar pagamento' })
  await registro.getByRole('button', { name: 'Aplicar desconto' }).click()
  await registro.getByLabel('Desconto (R$)').fill('10')
  await registro.getByRole('button', { name: 'Aplicar', exact: true }).click()
  await expect(page.getByText('Desconto aplicado')).toBeVisible()
  await expect(registro.getByText(/^R\$\s30,00$/).first()).toBeVisible()
  await registro.getByRole('button', { name: /Registrar R\$\s30,00 no Dinheiro/ }).click()
  await expect(page.getByText('Pagamento registrado', { exact: true })).toBeVisible()
  await expect(detalhe.getByText(/Pago no Dinheiro · R\$\s30,00/)).toBeVisible()
})
