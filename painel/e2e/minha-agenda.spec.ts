// E2E da Minha agenda (rodada 4): o barbeiro vê só o próprio dia, com atendimento, bloqueio e
// livres, e abre o detalhe só leitura, sem telefone e sem ações. Preparo pela API como ADMIN.
import { expect, test } from '@playwright/test'
import { agoraEmSaoPaulo, api } from './apoio'
import { SESSAO, usuarios } from './ambiente'

test.describe.configure({ mode: 'serial' })

const amanha = agoraEmSaoPaulo(1)
const CLIENTE = 'Cliente Minha Agenda E2E'

test.describe('preparo', () => {
  test.use({ storageState: SESSAO.admin })

  test('barbeiro com jornada, bloqueio e um atendimento amanhã', async ({ page }) => {
    await page.goto('/agenda')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    const semana = [1, 2, 3, 4, 5, 6, 7].map((d) => ({
      diaSemana: d,
      inicio: '09:00',
      fim: '18:00',
    }))
    const unidade = (
      await api<{ id: number }>(page, 'POST', '/v1/unidades', {
        nome: 'Unidade Minha Agenda E2E',
        endereco: 'Rua do Barbeiro, 1',
        telefone: '1133335555',
        antecedenciaCancelamentoHoras: 24,
      })
    ).id
    await api(page, 'PUT', `/v1/unidades/${unidade}/funcionamento`, semana)
    const servico = (
      await api<{ id: number }>(page, 'POST', '/v1/servicos', {
        nome: 'Corte Minha Agenda E2E',
        duracaoMinutos: 30,
        precoReferencia: '40.00',
      })
    ).id
    const barbeiro = (
      await api<{ id: number }>(page, 'POST', '/v1/barbeiros', {
        nome: usuarios.barbeiro.nome,
        telefone: usuarios.barbeiro.telefone,
        unidadeId: unidade,
      })
    ).id
    await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/servicos`, [
      { servicoId: servico, preco: '40.00' },
    ])
    await api(page, 'PUT', `/v1/barbeiros/${barbeiro}/jornada`, semana)
    await api(page, 'POST', `/v1/barbeiros/${barbeiro}/bloqueios`, {
      inicio: `${amanha.data}T15:00:00-03:00`,
      fim: `${amanha.data}T16:00:00-03:00`,
      motivo: 'Médico',
    })
    const cliente = (
      await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
        nome: CLIENTE,
        telefone: '11988880071',
      })
    ).cliente.id
    await api(page, 'POST', '/v1/agendamentos', {
      unidadeId: unidade,
      servicoIds: [servico],
      barbeiroId: barbeiro,
      clienteId: cliente,
      inicio: `${amanha.data}T10:00:00-03:00`,
    })
  })
})

test.describe('barbeiro', () => {
  test.use({ storageState: SESSAO.barbeiro })

  test('vê o próprio dia e o detalhe só leitura', async ({ page }) => {
    await page.goto(`/minha-agenda?data=${amanha.data}`)
    await expect(page.getByText('1 atendimento')).toBeVisible()
    await expect(page.getByText(/15:00–16:00 · .*Médico/)).toBeVisible()
    await expect(page.getByText(/Livre · 09:00–10:00/)).toBeVisible()
    await expect(page.getByRole('button', { name: 'Agendar' })).toHaveCount(0)
    await expect(page.getByRole('button', { name: 'Novo' })).toHaveCount(0)

    await page.getByRole('button', { name: new RegExp(CLIENTE) }).click()
    const detalhe = page.getByRole('dialog', { name: CLIENTE })
    await expect(detalhe.getByText(/Só consulta/)).toBeVisible()
    await expect(detalhe.getByText('Corte Minha Agenda E2E · 30 min')).toBeVisible()
    await expect(detalhe.getByText(/98888/)).toHaveCount(0)
    await expect(detalhe.getByRole('button', { name: 'Concluir' })).toHaveCount(0)
    await expect(detalhe.getByRole('button', { name: 'Cancelar agendamento' })).toHaveCount(0)
    await detalhe.getByRole('button', { name: 'Fechar' }).first().click()
    await expect(page).toHaveURL(/\/minha-agenda\?data=[\d-]+$/)

    await page.getByRole('button', { name: 'Dia anterior' }).click()
    await expect(page.getByText(/^Hoje · /)).toBeVisible()
  })
})
