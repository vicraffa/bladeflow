// Ambiente do jest-expo guardando o fetch do Node antes de o React Native/Expo trocá-lo pelo
// polyfill. O jest.setup.ts devolve esse fetch, que é o que o MSW intercepta.
const NativeEnvironment = require('jest-expo/src/preset/nativeEnvironment')

class Ambiente extends NativeEnvironment {
  constructor(...args) {
    super(...args)
    this.global.__fetchDoNode = this.global.fetch
  }
}

module.exports = Ambiente
module.exports.TestEnvironment = Ambiente
