// API pública da Agenda (ADR-0032): o que as outras telas podem importar. O resto é interno.
export { paraHora } from './grade'
export { useCancelarAgendamento } from './model/agenda'
export {
  etiquetasDe,
  itensDaLista,
  limitesDaGrade,
  montarColunas,
  paraCartao,
  statusNaAgenda,
} from './model/montagem'
export { textos as textosDaAgenda } from './textos'
export { useCorrecaoDeStatus } from './viewmodels/useCorrecaoDeStatus'
export { DialogoDeCorrigirStatus } from './views/DialogoDeCorrigirStatus'
export { ListaDoDia } from './views/ListaDoDia'
export { PainelDeDetalhe } from './views/Paineis'
