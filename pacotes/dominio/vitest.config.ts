import { defineConfig } from 'vitest/config'

export default defineConfig({
  test: {
    // Fuso do "aparelho" longe de São Paulo: as funções não podem depender dele.
    env: { TZ: 'Pacific/Auckland' },
  },
})
