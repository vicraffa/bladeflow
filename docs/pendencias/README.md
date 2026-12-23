# Pendências

Cada arquivo é uma decisão. Todas foram decididas entre 28 e 29/11/2026; novas dúvidas viram novos arquivos (P42 em diante). Ao decidir: preencha "Decisão", mude o status para **Decidido**, atualize esta tabela e `docs/SPEC.md`.

**Bloqueia o banco** = precisa ser resolvida antes das migrations.

| ID | Tema | Bloqueia o banco | Status |
|---|---|---|---|
| P01 | Status NAO_ATUALIZADO | Sim | Decidido |
| P02 | Acesso do barbeiro ao sistema | Não | Decidido |
| P03 | Estado "cancelamento agendado" da assinatura | Não mais | Decidido |
| P04 | Regra do "qualquer um" | Não | Decidido |
| P05 | Campo "para quem" no agendamento | Não mais | Decidido (simultâneos adiados) |
| P06 | Duração do plano em meses | Sim | Decidido |
| P07 | Uma assinatura ativa por cliente | Sim | Decidido |
| P08 | Contas de desenvolvedor e quem paga | Não | Decidido (revisto em 28/11: Hostinger) |
| P09 | Assinantes existentes na virada | Não | Decidido |
| P10 | Papéis LGPD e canal dos titulares | Não | Decidido (revisto em 28/11: Hostinger São Paulo) |
| P11 | Lembrete para cliente sem app | Não | Decidido |
| P12 | Mudanças de cadastro com agenda futura | Não | Decidido |
| P13 | Regras de encaixe pelo painel | Não | Decidido |
| P14 | Barbeiro em mais de uma unidade | Sim | Decidido |
| P15 | Múltiplos pagamentos, desconto, gorjeta, correção | Sim | Decidido |
| P16 | Visões de faturamento | Não | Decidido (detalhes dos relatórios em 07/12) |
| P17 | Produtos e fechamento de caixa | Não | Decidido |
| P18 | Sessão, tokens e 2FA | Não | Decidido (revisto em 28/11: duração deslizante no app, fixa no painel) |
| P19 | Proteção e parâmetros do SMS | Não | Decidido |
| P20 | WhatsApp como canal | Não | Decidido |
| P21 | Jobs com mais de uma instância | Não | Decidido (revisto em 28/11: heartbeat) |
| P22 | Versionamento da API e do app | Não | Decidido |
| P23 | Números de infraestrutura | Não | Decidido (revisto em 28/11: VPS + pgBackRest) |
| P24 | Plano de virada | Não | Decidido |
| P25 | Critérios de aceite | Não | Decidido |
| P26 | Campos e tabelas novos do modelo | Sim | Decidido |
| P27 | Permissões do painel: relatórios da atendente e equipe (detalhes da Equipe em 08/12) | Não | Decidido |
| P28 | Motivo obrigatório na correção de pagamento e autor na auditoria | Sim | Decidido |
| P29 | Pagamento na contratação e na renovação; limite de renovação antecipada | Não | Decidido |
| P30 | Campos e restrições definidos ao escrever o esquema (V2) | Sim | Decidido |
| P31 | Limites de tentativa no login | Sim | Decidido |
| P32 | Cadastro pelo app, provedor de SMS, teto e aceite de termos | Sim | Decidido |
| P33 | Cadastro da barbearia: agenda futura, conta do barbeiro e regras de cadastro | Não | Decidido |
| P34 | Reserva na agenda: janela, antecedência, "qualquer um", clientes da recepção e listas | Não | Decidido |
| P35 | Status, cancelamento e encaixe: finais, prazo, cancelar pelo app até o início, encaixe no funcionamento | Não | Decidido |
| P36 | Agenda futura nas mudanças de barbeiro: afetados, prévia, idsPrevia na query, sem antecedência na redistribuição, pendência sem barbeiro | Não | Decidido |
| P37 | Assinaturas: 2 PRs, recusa sem crédito, validações do plano, renovação, cancelamento e leitura pelas datas | Não | Decidido |
| P38 | Crédito na agenda: cobertura, avulso pela recepção, limite, devolução e leituras | Não | Decidido |
| P39 | Pagamento do atendimento: quando registrar, atendimento pago, gorjeta sem valor e pagamento do ciclo | Não | Decidido |
| P40 | Troca de senha de quem está logado: sessões, tentativas e dados da conta | Não | Decidido |
| P41 | Número de unidades: múltiplas, não só duas | Não | Decidido |
| P42 | Foto de perfil da equipe | Não | Decidido |
