// E2E de Clientes e ficha (rodada 3, painel PR 1): busca e filtro de assinatura na lista, ficha com a
// assinatura, os saldos e o ciclo pago, e a correção das observações. Preparo pela API.
import { expect, test } from '@playwright/test'
import { api } from './apoio'
import { SESSAO } from './ambiente'

test.use({ storageState: SESSAO.admin })
test.describe.configure({ mode: 'serial' })

let assinante = 0

test('prepara um cliente com assinatura e outro sem', async ({ page }) => {
  await page.goto('/clientes')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  const unidade = (
    await api<{ id: number }>(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Clientes E2E',
      endereco: 'Rua da Ficha, 1',
      telefone: '1133336666',
      antecedenciaCancelamentoHoras: 24,
    })
  ).id
  const servico = (
    await api<{ id: number }>(page, 'POST', '/v1/servicos', {
      nome: 'Corte Clientes E2E',
      duracaoMinutos: 30,
      precoReferencia: '40.00',
    })
  ).id
  const plano = (
    await api<{ id: number }>(page, 'POST', '/v1/planos', {
      nome: 'Plano Clientes E2E',
      preco: '89.90',
      duracaoMeses: 1,
      maxAgendamentosFuturos: 2,
      itens: [{ servicoId: servico, quantidadePorCiclo: 4 }],
    })
  ).id
  assinante = (
    await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
      nome: 'Fichado Assinante E2E',
      telefone: '11988880029',
    })
  ).cliente.id
  await api(page, 'POST', '/v1/clientes', { nome: 'Fichado Avulso E2E', telefone: '11988880039' })
  await api(page, 'POST', '/v1/assinaturas', {
    clienteId: assinante,
    planoId: plano,
    unidadeId: unidade,
    forma: 'PIX',
  })
})

test('lista: busca por nome, filtro de assinatura e "Sem acesso ao app"', async ({ page }) => {
  test.skip(assinante === 0, 'Sem preparo.')
  await page.goto('/clientes')
  await page.getByRole('searchbox', { name: 'Buscar por nome ou telefone' }).fill('fichado')
  await expect(page).toHaveURL(/busca=fichado/)
  const tabela = page.getByRole('table')
  await expect(tabela.getByRole('row')).toHaveCount(3)
  await expect(tabela.getByText('Plano Clientes E2E · Ativa · até', { exact: false })).toBeVisible()
  await expect(tabela.getByText('Sem acesso ao app')).toHaveCount(2)

  await page.getByRole('combobox', { name: 'Assinatura' }).selectOption('SEM')
  await expect(tabela.getByRole('row')).toHaveCount(2)
  await expect(tabela.getByText('Fichado Avulso E2E')).toBeVisible()
  await expect(tabela.getByText('Sem assinatura')).toBeVisible()
})

test('ficha: assinatura com saldo, ciclo pago e observações salvas', async ({ page }) => {
  test.skip(assinante === 0, 'Sem preparo.')
  await page.goto('/clientes?busca=fichado&assinatura=COM')
  await page.getByRole('link', { name: 'Ver ficha de Fichado Assinante E2E' }).first().click()
  await expect(page).toHaveURL(new RegExp(`/clientes/${assinante}$`))
  await expect(page.getByRole('heading', { name: 'Fichado Assinante E2E' })).toBeVisible()

  const assinatura = page.getByRole('region', { name: 'Assinatura' })
  await expect(assinatura.getByText('Plano Clientes E2E')).toBeVisible()
  await expect(assinatura.getByText(/^Ciclo 1 · /)).toBeVisible()
  await expect(assinatura.getByText('0 usados · 0 reservados · 4 de 4 disponíveis')).toBeVisible()
  const ciclos = page.getByRole('region', { name: 'Histórico de ciclos' })
  await expect(ciclos.getByText(/R\$\s89,90/)).toBeVisible()
  await expect(ciclos.getByText('Pix', { exact: true })).toBeVisible()
  await expect(
    page
      .getByRole('region', { name: 'Histórico de atendimentos' })
      .getByText('Nenhum atendimento ainda.'),
  ).toBeVisible()

  const dados = page.getByRole('region', { name: 'Dados do cliente' })
  await expect(dados.getByRole('button', { name: 'Salvar' })).toBeDisabled()
  await dados.getByLabel('Observações').fill('Prefere tesoura')
  await dados.getByRole('button', { name: 'Salvar' }).click()
  await expect(page.getByText('Dados do cliente salvos')).toBeVisible()
  await page.reload()
  await expect(
    page.getByRole('region', { name: 'Dados do cliente' }).getByLabel('Observações'),
  ).toHaveValue('Prefere tesoura')
})
