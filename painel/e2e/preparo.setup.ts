// Preparo do E2E: cria por SQL, no banco do E2E, os usuários com um só perfil (não há rota de
// Equipe ainda) e guarda a sessão de cada perfil para não bater no limite de logins por IP.
import { expect, test as preparo } from '@playwright/test'
import { criarUsuarioComPerfil, SENHA, SESSAO, usuarios } from './ambiente'

preparo('usuários com um só perfil', () => {
  criarUsuarioComPerfil(usuarios.atendente, 'ATENDENTE')
  criarUsuarioComPerfil(usuarios.barbeiro, 'BARBEIRO')
  criarUsuarioComPerfil(usuarios.cliente, 'CLIENTE')
})

for (const perfil of ['admin', 'atendente', 'barbeiro'] as const) {
  preparo(`sessão de ${perfil}`, async ({ page }) => {
    await page.goto('/login')
    await page.getByLabel('Telefone').fill(usuarios[perfil].telefone)
    await page.getByLabel('Senha').fill(SENHA)
    await page.getByRole('button', { name: 'Entrar' }).click()
    await expect(page).toHaveURL(perfil === 'barbeiro' ? /\/minha-agenda$/ : /\/agenda$/)
    await page.context().storageState({ path: SESSAO[perfil] })
  })
}
