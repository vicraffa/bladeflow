// MVVM leve com hooks (ADR-0020): a View só apresenta. Dentro de `views/` não se importa o
// cliente de API, o TanStack Query nem os hooks do model; tipos do model são permitidos.
// Telas (ADR-0032): uma tela só usa outra pelo `index.ts` público dela (`@/features/<tela>`),
// e o import relativo não sai da pasta da tela: `../../` numa camada (views/, model/,
// viewmodels/, paginas/) e `../` na raiz da tela chegariam a outra tela. O `import()`
// dinâmico segue as mesmas regras. `shared/` não importa de nenhuma tela.
// No ESLint flat, a última configuração de uma regra vence; por isso as restrições
// ficam neste arquivo, e cada bloco repete as que valem para os seus arquivos.

const mensagem =
  'A View só apresenta (ADR-0020): receba os dados do ViewModel por props em vez de chamar a API.'
const mensagemDaTela =
  'Uma tela só usa outra pelo index.ts público dela (ADR-0032): importe de @/features/<tela>. Dentro da mesma tela, use caminho relativo.'
const mensagemDoRelativo =
  'Não saia da pasta da tela com import relativo (ADR-0032): para outra tela, importe de @/features/<tela>; para shared, lib ou app, use @/.'
const mensagemDoShared =
  'shared/ é genérico e não importa de nenhuma tela (ADR-0032): mova a peça para shared/ ou deixe-a na tela.'

const telaPorDentro = { group: ['@/features/*/*'], message: mensagemDaTela }
const sairDaCamada = { group: ['../../*'], message: mensagemDoRelativo }
const sairDaRaiz = { group: ['../*'], message: mensagemDoRelativo }
const telaNoShared = {
  group: ['@/features', '@/features/*', '**/features', '**/features/*'],
  message: mensagemDoShared,
}

// `import()` dinâmico: o no-restricted-imports não olha, então vai pelo no-restricted-syntax.
// O esquery não aceita `/` dentro da regex do seletor; por isso a barra vira `\x2F`.
const dinamico = (regex, message) => ({
  selector: `ImportExpression[source.value=/${regex}/]`,
  message,
})
const dinamicoTelaPorDentro = dinamico('^@\\x2Ffeatures\\x2F[^\\x2F]+\\x2F', mensagemDaTela)
const dinamicoSairDaCamada = dinamico('^\\.\\.\\x2F\\.\\.\\x2F', mensagemDoRelativo)
const dinamicoSairDaRaiz = dinamico('^\\.\\.\\x2F', mensagemDoRelativo)
const dinamicoTelaNoShared = dinamico(
  '(^@\\x2Ffeatures($|\\x2F))|(\\x2Ffeatures($|\\x2F))',
  mensagemDoShared,
)

const restricoesDaView = {
  paths: [
    { name: '@bladeflow/api-client', message: mensagem },
    { name: 'openapi-fetch', message: mensagem },
    { name: '@tanstack/react-query', message: mensagem },
  ],
  patterns: [
    { group: ['@/lib/api', '@/lib/api/*', '**/lib/api'], message: mensagem },
    { group: ['**/model', '**/model/*'], message: mensagem, allowTypeImports: true },
    { group: ['@/features/*'], importNamePattern: '^use', message: mensagem },
  ],
}

const restricoes = (opcoes) => ({
  'no-restricted-imports': 'off',
  '@typescript-eslint/no-restricted-imports': ['error', opcoes],
})

/** @type {import('eslint').Linter.Config[]} */
export const mvvm = [
  {
    files: ['**/features/**/*.{ts,tsx}'],
    ignores: ['**/features/previa/**'],
    rules: {
      ...restricoes({ patterns: [telaPorDentro, sairDaCamada] }),
      'no-restricted-syntax': ['error', dinamicoTelaPorDentro, dinamicoSairDaCamada],
    },
  },
  {
    // Arquivos na raiz da tela (index.ts, textos.ts...).
    files: ['**/features/*/*.{ts,tsx}'],
    ignores: ['**/features/previa/**'],
    rules: {
      ...restricoes({ patterns: [telaPorDentro, sairDaRaiz] }),
      'no-restricted-syntax': ['error', dinamicoTelaPorDentro, dinamicoSairDaRaiz],
    },
  },
  {
    files: ['**/views/**/*.{ts,tsx}'],
    rules: restricoes({
      paths: restricoesDaView.paths,
      patterns: [...restricoesDaView.patterns, telaPorDentro, sairDaCamada],
    }),
  },
  {
    files: ['**/shared/**/*.{ts,tsx}'],
    rules: {
      ...restricoes({ patterns: [telaNoShared] }),
      'no-restricted-syntax': ['error', dinamicoTelaNoShared],
    },
  },
  {
    // shared/views/ é View e também é shared: soma as duas restrições.
    files: ['**/shared/views/**/*.{ts,tsx}'],
    rules: restricoes({
      paths: restricoesDaView.paths,
      patterns: [...restricoesDaView.patterns, telaNoShared],
    }),
  },
]

export default mvvm
