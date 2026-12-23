import base from '@bladeflow/config-eslint'
import mvvm from '@bladeflow/config-eslint/mvvm'
import react from '@bladeflow/config-eslint/react'

export default [
  { ignores: ['dist/**', '.expo/**', 'expo-env.d.ts'] },
  ...base,
  ...react,
  ...mvvm,
  {
    // Configurações do Expo, do Metro, do Babel, do Jest e do Tailwind são CommonJS.
    files: ['*.config.js', 'jest.ambiente.js'],
    rules: { '@typescript-eslint/no-require-imports': 'off' },
  },
  {
    // Rotas do Expo Router exportam a tela por padrão junto de opções.
    files: ['app/**/*.tsx'],
    rules: { 'react-refresh/only-export-components': 'off' },
  },
]
