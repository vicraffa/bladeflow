// API pública dos Relatórios (ADR-0032): o que as outras telas podem importar. O resto é interno.
export { textos as textosDosRelatorios } from './textos'
export { useFiltroDoRelatorio } from './viewmodels/periodo'
export { useProducaoVM } from './viewmodels/visoes'
export { BarraDoPeriodo, Cartoes, EstadoDoRelatorio, TabelaDoRelatorio } from './views/comum'
