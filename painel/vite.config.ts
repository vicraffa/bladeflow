import { fileURLToPath, URL } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Em desenvolvimento o painel e a API ficam na mesma origem pelo proxy: os cookies
// SameSite=Strict e o CSRF funcionam como em produção, onde o Caddy serve os dois (ADR-0019).
const api = process.env.BLADEFLOW_API_URL ?? 'http://localhost:8080'
const porta = Number(process.env.BLADEFLOW_PAINEL_PORTA ?? 5173)

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    port: porta,
    strictPort: true,
    proxy: {
      '/v1': { target: api, changeOrigin: false },
    },
  },
})
