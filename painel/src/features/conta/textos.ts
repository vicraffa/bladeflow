import type { MapaDeErros } from '@/lib/erros'

export const textos = {
  titulo: 'Conta',
  secaoDados: 'Seus dados',
  nome: 'Nome',
  telefone: 'Telefone',
  perfis: 'Perfis',
  dadosAjuda: 'Para mudar o nome ou o telefone, fale com o administrador da barbearia.',
  perfil: { ADMIN: 'Admin', ATENDENTE: 'Atendente', BARBEIRO: 'Barbeiro' } as Record<
    string,
    string
  >,
  secaoSenha: 'Trocar senha',
  senhaAjuda: 'Esta sessão continua aberta. As outras sessões da sua conta são encerradas.',
  senhaAtual: 'Senha atual',
  novaSenha: 'Nova senha',
  novaSenhaAjuda: 'De 8 a 128 caracteres.',
  confirmacao: 'Repita a nova senha',
  mostrarSenhas: 'Mostrar senhas',
  trocar: 'Trocar senha',
  trocando: 'Trocando…',
  trocada: 'Senha trocada',
  trocadaAjuda: 'As outras sessões da sua conta foram encerradas.',
  secaoSair: 'Sair',
  sairAjuda: 'Encerra a sessão neste navegador.',
  sair: 'Sair',
  saindo: 'Saindo…',
  erroAoCarregar: 'Não foi possível carregar os seus dados.',
  tentarDeNovo: 'Tentar de novo',
  validacao: {
    senhaAtual: 'Informe a senha atual.',
    novaSenha: 'Use de 8 a 128 caracteres.',
    senhasDiferentes: 'As senhas não são iguais.',
  },
  senhaAtualIncorreta: 'A senha atual não confere.',
  erros: {
    LIMITE_TENTATIVAS: {
      titulo: 'Muitas tentativas',
      mensagem: 'Espere alguns minutos e tente de novo.',
    },
  } satisfies MapaDeErros,
}
