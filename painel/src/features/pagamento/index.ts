// API pública do Pagamento (ADR-0032): o que as outras telas podem importar. O resto é interno.
export { textos as textosDoPagamento, type FormaDePagamento } from './textos'
export {
  MOTIVO_MAXIMO,
  MOTIVO_MINIMO,
  usePagamentoDoDetalheVM,
  type PagamentoDoDetalheVM,
} from './viewmodels/usePagamentoDoDetalheVM'
export { EscolhaDaForma } from './views/DialogoDeRegistrarPagamento'
export { DialogoDeAnularPagamento, DialogoDeCorrigirPagamento } from './views/DialogosDoPagamento'
export { RegistrarPagamento } from './views/RegistrarPagamento'
