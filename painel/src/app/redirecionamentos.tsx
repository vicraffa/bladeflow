import { Navigate, useLocation, useParams } from 'react-router'

// Barbeiros saíram do Cadastros (Tarefa G): o endereço antigo leva para a aba na Equipe, com a unidade.
export function RedirecionarParaEquipe() {
  const { id } = useParams()
  const { search } = useLocation()
  return <Navigate to={`/equipe/barbeiros${id ? `/${id}` : ''}${search}`} replace />
}
