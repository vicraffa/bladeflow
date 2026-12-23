// Jest com jest-expo (docs/padroes/frontend.md). Com o pnpm, os pacotes ficam em
// node_modules/.pnpm, por isso o padrão de transformação aceita esse prefixo. O MSW e as
// dependências dele são ESM e também passam pelo Babel.
/** @type {import('jest').Config} */
module.exports = {
  preset: 'jest-expo',
  // O renderRouter do Expo Router liga os timers falsos. O fetch do Node (e o MSW) depende de
  // nextTick, setImmediate e queueMicrotask reais para entregar as respostas.
  fakeTimers: { doNotFake: ['nextTick', 'setImmediate', 'queueMicrotask'] },
  // O primeiro teste de cada arquivo carrega o Expo Router inteiro. No CI, rodando junto com os
  // testes do painel, isso passou dos 5 s padrão do Jest.
  testTimeout: 20_000,
  testEnvironment: '<rootDir>/jest.ambiente.js',
  setupFilesAfterEnv: ['<rootDir>/jest.setup.ts'],
  // O preset não transforma .mjs.
  transform: { '\\.mjs$': 'babel-jest' },
  moduleNameMapper: {
    '^@/(.*)$': '<rootDir>/src/$1',
    // O CSS do NativeWind só existe no build (Metro).
    '\\.css$': '<rootDir>/src/testes/estilo.js',
  },
  testPathIgnorePatterns: ['/node_modules/', '/dist/'],
  transformIgnorePatterns: [
    'node_modules/(?!(?:\\.pnpm/[^/]+/node_modules/)?((jest-)?react-native|@react-native(-community)?|expo(nent)?|@expo(nent)?/.*|expo-.*|react-navigation|@react-navigation/.*|nativewind|react-native-css-interop|msw|@msw/.*|@mswjs/.*|@open-draft/.*|rettime|cookie|headers-polyfill|outvariant|until-async|is-node-process|set-cookie-parser|tough-cookie|tldts|tldts-core|strict-event-emitter|standard-navigation|@bladeflow/.*))',
  ],
}
