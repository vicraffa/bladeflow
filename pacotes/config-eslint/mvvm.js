// MVVM leve com hooks (ADR-0020): a View só apresenta. Dentro de `views/` não se importa o
// cliente de API, o TanStack Query nem os hooks do model; tipos do model são permitidos.

const mensagem =
  'A View só apresenta (ADR-0020): receba os dados do ViewModel por props em vez de chamar a API.'

/** @type {import('eslint').Linter.Config[]} */
export const mvvm = [
  {
    files: ['**/views/**/*.{ts,tsx}'],
    rules: {
      'no-restricted-imports': 'off',
      '@typescript-eslint/no-restricted-imports': [
        'error',
        {
          paths: [
            { name: '@bladeflow/api-client', message: mensagem },
            { name: 'openapi-fetch', message: mensagem },
            { name: '@tanstack/react-query', message: mensagem },
          ],
          patterns: [
            { group: ['@/lib/api', '@/lib/api/*', '**/lib/api'], message: mensagem },
            { group: ['**/model', '**/model/*'], message: mensagem, allowTypeImports: true },
          ],
        },
      ],
    },
  },
]

export default mvvm
