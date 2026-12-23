// Os erros da API ficam no cliente compartilhado com o app (@bladeflow/api-client, ADR-0032).
export {
  ErroDaApi,
  MENSAGEM_GENERICA,
  errosDeCampo,
  problemaSchema,
  textoDoErro,
} from '@bladeflow/api-client'
export type { MapaDeErros, Problema, TextoDeErro } from '@bladeflow/api-client'
