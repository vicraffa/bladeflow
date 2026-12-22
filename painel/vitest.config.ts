import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/testes/setup.ts'],
    include: ['src/**/*.test.{ts,tsx}'],
    css: false,
    // Cada teste pode ter várias esperas de até 3 s (setup.ts); 5 s (o padrão) ficaria curto.
    testTimeout: 15000,
    // Fuso do "aparelho" longe de São Paulo: a interface não pode depender dele.
    env: { TZ: 'Asia/Tokyo' },
  },
})
