import type { MapaDeErros } from '@bladeflow/api-client'

export const textos = {
  entrar: {
    titulo: 'Entrar',
    subtitulo: 'Use o telefone e a senha da sua conta na barbearia.',
    telefone: 'Telefone',
    telefoneExemplo: '(11) 98765-4321',
    senha: 'Senha',
    entrar: 'Entrar',
    entrando: 'Entrando…',
    esqueci: 'Esqueci minha senha',
    criarConta: 'Criar conta',
    semConta: 'Ainda não tem conta?',
    primeiroAcesso:
      'Já é cliente e foi cadastrado na barbearia? Use "Esqueci minha senha" para criar a sua.',
  },
  cadastro: {
    titulo: 'Criar conta',
    subtitulo: 'Enviaremos um código por SMS para confirmar o seu telefone.',
    nome: 'Nome',
    nomeExemplo: 'Como a barbearia vai chamar você',
    telefone: 'Telefone',
    senha: 'Senha',
    senhaAjuda: 'De 8 a 128 caracteres.',
    confirmarSenha: 'Repita a senha',
    termos: (versao: string) =>
      `Li e aceito os termos de uso e a política de privacidade (versão ${versao}).`,
    termosCarregando: 'Carregando a versão dos termos…',
    termosIndisponiveis: 'Não foi possível carregar os termos. Tente de novo.',
    continuar: 'Continuar',
    enviando: 'Enviando…',
    jaTenhoConta: 'Já tenho conta',
  },
  codigo: {
    titulo: 'Digite o código',
    subtitulo: (telefone: string) =>
      `Se o número ${telefone} puder receber, o código chega por SMS em instantes.`,
    codigo: 'Código',
    codigoAjuda: '6 números. Vale por 5 minutos.',
    confirmar: 'Confirmar e entrar',
    confirmando: 'Confirmando…',
    reenviar: 'Enviar outro código',
    reenviado: 'Pedimos um novo código. Ele substitui o anterior.',
    outroNumero: 'Usar outro telefone',
  },
  recuperacao: {
    titulo: 'Recuperar senha',
    subtitulo: 'Enviaremos um código por SMS para o telefone da sua conta.',
    telefone: 'Telefone',
    enviarCodigo: 'Enviar código',
    enviando: 'Enviando…',
    novaSenha: 'Nova senha',
    novaSenhaAjuda: 'De 8 a 128 caracteres.',
    confirmarSenha: 'Repita a nova senha',
    salvar: 'Salvar e entrar',
    salvando: 'Salvando…',
    voltar: 'Voltar para o login',
  },
  inicio: {
    saudacao: (nome: string) => `Olá, ${nome}`,
    telefone: 'Telefone da conta',
    carregando: 'Carregando a sua conta…',
    erro: 'Não foi possível carregar a sua conta.',
    tentarDeNovo: 'Tentar de novo',
    emBreve: 'Em breve você vai agendar e acompanhar a sua assinatura por aqui.',
    sair: 'Sair',
    saindo: 'Saindo…',
  },
  validacao: {
    nome: 'Informe o seu nome.',
    nomeLongo: 'Use até 120 caracteres.',
    telefone: 'Informe o telefone com DDD.',
    senha: 'Informe a senha.',
    novaSenha: 'Use de 8 a 128 caracteres.',
    senhasDiferentes: 'As senhas não são iguais.',
    codigo: 'O código tem 6 números.',
    termos: 'Para criar a conta, aceite os termos.',
  },
}

export const errosDaConta: MapaDeErros = {
  CREDENCIAIS_INVALIDAS: { titulo: 'Telefone ou senha incorretos.' },
  LIMITE_TENTATIVAS: {
    titulo: 'Muitas tentativas.',
    mensagem: 'Espere alguns minutos e tente de novo.',
  },
  LIMITE_ENVIO: {
    titulo: 'Um código já foi enviado há pouco.',
    mensagem: 'Espere um minuto para pedir outro.',
  },
  ENVIO_INDISPONIVEL: {
    titulo: 'O envio de SMS está indisponível agora.',
    mensagem: 'Tente de novo mais tarde.',
  },
  CODIGO_INVALIDO: { titulo: 'Código inválido ou vencido.', mensagem: 'Peça um novo código.' },
  TERMOS_DESATUALIZADOS: {
    titulo: 'Os termos foram atualizados.',
    mensagem: 'Leia e aceite a versão nova para continuar.',
  },
  SESSAO_INVALIDA: { titulo: 'Sua sessão terminou. Entre de novo.' },
}
