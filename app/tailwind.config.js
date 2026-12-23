// Tokens do design (docs/padroes/design.md), os mesmos do painel. Cor, espaço ou raio fora
// desta lista exige atualizar o design.md junto.
/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ['./app/**/*.{ts,tsx}', './src/**/*.{ts,tsx}'],
  presets: [require('nativewind/preset')],
  theme: {
    extend: {
      colors: {
        background: '#ffffff',
        foreground: '#09090b',
        card: '#ffffff',
        sidebar: '#fafafa',
        muted: { DEFAULT: '#f4f4f5', foreground: '#71717a' },
        secondary: { DEFAULT: '#f4f4f5', foreground: '#18181b' },
        accent: '#f4f4f5',
        border: '#e4e4e7',
        input: '#d4d4d8',
        ring: '#005c9e',
        primary: { DEFAULT: '#005c9e', foreground: '#ffffff', subtle: '#e8f1f8' },
        destructive: { DEFAULT: '#dc2626', foreground: '#ffffff' },
        atencao: { bg: '#fffbeb', borda: '#fcd34d', texto: '#92400e' },
        sucesso: { bg: '#f0fdf4', borda: '#86efac', texto: '#15803d' },
      },
      borderRadius: { sm: '6px', md: '8px', lg: '12px' },
    },
  },
  plugins: [],
}
