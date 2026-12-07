// E2E das Assinaturas (rodada 3, painel PR 2): o ADMIN contrata pela ficha com o pagamento junto,
// renova antes do vencimento, cancela e desfaz, e corrige o pagamento do ciclo; a atendente vê a
// lista sem os botões. Preparo pela API.
import { expect, test } from '@playwright/test'
import { api } from './apoio'
import { SESSAO } from './ambiente'

test.describe.configure({ mode: 'serial' })

let cliente = 0

test.describe('ADMIN', () => {
  test.use({ storageState: SESSAO.admin })

  test('prepara plano, unidade e cliente', async ({ page }) => {
    await page.goto('/assinaturas')
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await api(page, 'POST', '/v1/unidades', {
      nome: 'Unidade Assinaturas E2E',
      endereco: 'Rua do Plano, 1',
      telefone: '1133338888',
      antecedenciaCancelamentoHoras: 24,
    })
    const servico = (
      await api<{ id: number }>(page, 'POST', '/v1/servicos', {
        nome: 'Corte Assinaturas E2E',
        duracaoMinutos: 30,
        precoReferencia: '40.00',
      })
    ).id
    await api(page, 'POST', '/v1/planos', {
      nome: 'Plano Assinaturas E2E',
      preco: '79.90',
      duracaoMeses: 1,
      maxAgendamentosFuturos: 2,
      itens: [{ servicoId: servico, quantidadePorCiclo: 2 }],
    })
    cliente = (
      await api<{ cliente: { id: number } }>(page, 'POST', '/v1/clientes', {
        nome: 'Assinante Painel E2E',
        telefone: '11988880049',
      })
    ).cliente.id
  })

  test('contrata pela ficha, renova, cancela, desfaz e corrige o pagamento do ciclo', async ({
    page,
  }) => {
    test.skip(cliente === 0, 'Sem preparo.')
    await page.goto(`/clientes/${cliente}`)
    const bloco = page.getByRole('region', { name: 'Assinatura' })
    await bloco.getByRole('button', { name: 'Contratar assinatura' }).click()

    const contratar = page.getByRole('dialog', { name: 'Contratar assinatura' })
    await contratar.getByRole('radio', { name: /Plano Assinaturas E2E/ }).click()
    await contratar
      .getByLabel('Unidade do pagamento')
      .selectOption({ label: 'Unidade Assinaturas E2E' })
    await contratar.getByRole('radio', { name: 'Pix' }).click()
    await contratar.getByRole('button', { name: /Contratar e receber R\$\s79,90 no Pix/ }).click()
    await expect(page.getByText('Assinatura contratada', { exact: true })).toBeVisible()
    await expect(bloco.getByText(/^Ciclo 1 · /)).toBeVisible()

    await bloco.getByRole('button', { name: 'Renovar' }).click()
    const renovar = page.getByRole('dialog', { name: 'Renovar assinatura' })
    await expect(renovar.getByText(/O novo ciclo começa em .*no fim do ciclo atual/)).toBeVisible()
    await renovar
      .getByLabel('Unidade do pagamento')
      .selectOption({ label: 'Unidade Assinaturas E2E' })
    await renovar.getByRole('button', { name: /Renovar e receber R\$\s79,90 no Dinheiro/ }).click()
    await expect(page.getByText('Assinatura renovada', { exact: true })).toBeVisible()
    await expect(bloco.getByText(/^Ciclo 2 já pago, começa em/)).toBeVisible()
    await expect(bloco.getByRole('button', { name: 'Renovar' })).toBeDisabled()

    await bloco.getByRole('button', { name: 'Cancelar', exact: true }).click()
    const cancelar = page.getByRole('dialog', { name: 'Cancelar assinatura' })
    await expect(cancelar.getByText(/sem reembolso/)).toBeVisible()
    await cancelar.getByRole('button', { name: 'Cancelar no fim do ciclo' }).click()
    await expect(page.getByText('Cancelamento agendado', { exact: true }).first()).toBeVisible()
    await bloco.getByRole('button', { name: 'Desfazer cancelamento' }).click()
    await expect(page.getByText('Cancelamento desfeito', { exact: true })).toBeVisible()
    await expect(bloco.getByRole('button', { name: 'Cancelar', exact: true })).toBeVisible()

    const ciclos = page.getByRole('region', { name: 'Histórico de ciclos' })
    await ciclos.getByRole('button', { name: 'Corrigir o pagamento do ciclo 1' }).click()
    const correcao = page.getByRole('dialog', { name: 'Corrigir pagamento' })
    await correcao.getByRole('radio', { name: 'Cartão' }).click()
    await correcao.getByLabel('Motivo da correção').fill('Pagou no cartão')
    await correcao.getByRole('button', { name: 'Salvar correção' }).click()
    await expect(page.getByText('Pagamento corrigido', { exact: true })).toBeVisible()
    await expect(ciclos.getByText('Cartão', { exact: true })).toBeVisible()
  })
})

test.describe('ATENDENTE', () => {
  test.use({ storageState: SESSAO.atendente })

  test('vê as assinaturas sem os botões', async ({ page }) => {
    test.skip(cliente === 0, 'Sem preparo.')
    await page.goto('/assinaturas')
    const linha = page.getByRole('row', { name: 'Assinante Painel E2E' })
    await expect(linha.getByText('Renovada · ciclo 2 pago')).toBeVisible()
    await expect(page.getByText('Só o administrador contrata, renova e cancela.')).toBeVisible()
    await expect(page.getByRole('button', { name: 'Renovar' })).toHaveCount(0)
    await page.goto(`/clientes/${cliente}`)
    await expect(page.getByRole('heading', { name: 'Assinante Painel E2E' })).toBeVisible()
    await expect(page.getByRole('button', { name: /Corrigir o pagamento/ })).toHaveCount(0)
  })
})
