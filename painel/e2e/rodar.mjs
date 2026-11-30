// `pnpm --filter painel e2e`: sobe o PostgreSQL do E2E (porta 5433, dados em memória), roda o
// Playwright (que sobe a API na 8082 e o painel na 5180) e derruba o banco no fim, passe ou não.
import { spawnSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'

const compose = fileURLToPath(new URL('./compose.e2e.yaml', import.meta.url))
const cli = fileURLToPath(new URL('../node_modules/@playwright/test/cli.js', import.meta.url))
const painel = fileURLToPath(new URL('..', import.meta.url))

function docker(...args) {
  return spawnSync('docker', ['compose', '-f', compose, ...args], { stdio: 'inherit' })
}

const subida = docker('up', '-d', '--wait')
if (subida.status !== 0) {
  docker('down', '-v')
  process.exit(subida.status ?? 1)
}

let status
try {
  const testes = spawnSync(process.execPath, [cli, 'test', ...process.argv.slice(2)], {
    stdio: 'inherit',
    cwd: painel,
  })
  status = testes.status ?? 1
} finally {
  docker('down', '-v')
}
process.exit(status)
