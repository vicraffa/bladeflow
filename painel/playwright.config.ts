// E2E do painel (ADR-0019): navegador real contra a API da worktree (perfil local) num
// PostgreSQL 18 só do E2E (e2e/compose.e2e.yaml, porta 5433) e o painel em `vite dev`.
// Rode com `pnpm --filter painel e2e` (sobe e derruba o banco do E2E).
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig, devices } from '@playwright/test'
import { PORTA_API, PORTA_PAINEL, SENHA, URL_PAINEL, usuarios } from './e2e/ambiente'

const pastaDaApi = fileURLToPath(new URL('../api', import.meta.url))
const mvnw = process.platform === 'win32' ? `"${join(pastaDaApi, 'mvnw.cmd')}"` : './mvnw'

export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  workers: 1,
  retries: 0,
  forbidOnly: true,
  reporter: [['list']],
  timeout: 30_000,
  use: {
    baseURL: URL_PAINEL,
    locale: 'pt-BR',
    timezoneId: 'America/Sao_Paulo',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'preparo', testMatch: /preparo\.setup\.ts/ },
    {
      name: 'chromium',
      dependencies: ['preparo'],
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } },
    },
  ],
  webServer: [
    {
      name: 'api',
      command: `${mvnw} -q spring-boot:run -Dspring-boot.run.profiles=local`,
      cwd: pastaDaApi,
      url: `http://localhost:${PORTA_API}/actuator/health`,
      timeout: 300_000,
      reuseExistingServer: false,
      stdout: 'ignore',
      stderr: 'pipe',
      env: {
        SERVER_PORT: String(PORTA_API),
        SPRING_DOCKER_COMPOSE_ENABLED: 'false',
        SPRING_DATASOURCE_URL: 'jdbc:postgresql://localhost:5433/bladeflow',
        SPRING_DATASOURCE_USERNAME: 'bladeflow',
        SPRING_DATASOURCE_PASSWORD: 'bladeflow',
        BLADEFLOW_ADMIN_INICIAL_NOME: usuarios.admin.nome,
        BLADEFLOW_ADMIN_INICIAL_TELEFONE: usuarios.admin.telefone,
        BLADEFLOW_ADMIN_INICIAL_SENHA: SENHA,
      },
    },
    {
      name: 'painel',
      command: `node ./node_modules/vite/bin/vite.js --port ${PORTA_PAINEL} --strictPort`,
      url: URL_PAINEL,
      timeout: 60_000,
      reuseExistingServer: false,
      env: {
        BLADEFLOW_API_URL: `http://localhost:${PORTA_API}`,
        BLADEFLOW_PAINEL_PORTA: String(PORTA_PAINEL),
      },
    },
  ],
})
