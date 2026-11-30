import type { MapaDeErros } from '@/lib/erros'

export const textos = {
  marca: 'BladeFlow',
  login: {
    destaque: 'A agenda das duas unidades em um só lugar.',
    destaqueApoio:
      'Agendamentos, encaixes, assinaturas e pagamentos da barbearia, do balcão ou do celular.',
    rodapeMarca: 'Painel da barbearia · v1',
    titulo: 'Entrar no painel',
    subtitulo: 'Use o telefone e a senha cadastrados pela barbearia.',
    telefone: 'Telefone',
    telefoneExemplo: '(11) 98765-4321',
    senha: 'Senha',
    entrar: 'Entrar',
    entrando: 'Entrando…',
    esqueci: 'Esqueci minha senha',
    primeiroAcesso: 'Primeiro acesso? Use "Esqueci minha senha" para criar a sua.',
    sessaoEncerrada: 'Sua sessão terminou. Entre de novo.',
  },
  recuperacao: {
    titulo: 'Recuperar senha',
    subtituloTelefone: 'Enviaremos um código por SMS para o telefone cadastrado.',
    subtituloCodigo: 'Digite o código recebido por SMS e escolha a nova senha.',
    telefone: 'Telefone',
    enviarCodigo: 'Enviar código',
    enviando: 'Enviando…',
    codigo: 'Código',
    codigoAjuda: '6 números. Vale por 5 minutos.',
    novaSenha: 'Nova senha',
    novaSenhaAjuda: 'Pelo menos 8 caracteres.',
    confirmarSenha: 'Repita a nova senha',
    salvar: 'Salvar e entrar',
    salvando: 'Salvando…',
    outroNumero: 'Usar outro telefone',
    voltar: 'Voltar para o login',
    codigoEnviado: 'Se o telefone tiver conta, o código chega por SMS em instantes.',
  },
  validacao: {
    telefone: 'Informe o telefone com DDD.',
    senha: 'Informe a senha.',
    codigo: 'O código tem 6 números.',
    novaSenha: 'Use de 8 a 128 caracteres.',
    senhasDiferentes: 'As senhas não são iguais.',
  },
  perfis: {
    ADMIN: 'Admin',
    ATENDENTE: 'Atendente',
    BARBEIRO: 'Barbeiro',
  } as Record<string, string>,
  sair: 'Sair',
}

export const errosDaSessao: MapaDeErros = {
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
  CONTA_DESATIVADA: {
    titulo: 'Esta conta está desativada.',
    mensagem: 'Fale com o administrador da barbearia.',
  },
  SESSAO_INVALIDA: { titulo: 'Sua sessão terminou. Entre de novo.' },
}
