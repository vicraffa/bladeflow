// API pública das Assinaturas (ADR-0032): o que as outras telas podem importar. O resto é interno.
export { textos as textosDaAssinatura } from './textos'
export {
  acoesPossiveis,
  useAcoesDaAssinatura,
  type AcoesDaAssinaturaVM,
} from './viewmodels/useAcoesDaAssinatura'
export { AcoesDaLinha } from './views/Assinaturas'
export { DialogosDaAssinatura } from './views/Dialogos'
