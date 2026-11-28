# P25 — Critérios de aceite

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

1. O admin cadastra 2 unidades, 6 barbeiros com jornadas e serviços, 8 serviços e 2 planos em até 30 minutos.
2. O cliente se cadastra com SMS e agenda. Cadastro não verificado libera o telefone após 1 hora.
3. Nenhuma sobreposição, nem parcial, entre app e painel: teste com 20 requisições simultâneas para o mesmo horário resulta em exatamente 1 sucesso.
4. Agendamento de assinante reserva o crédito; o app mostra "usado" e "reservado" separados.
5. Cancelamento pelo cliente dentro do prazo devolve o crédito; fora do prazo, cancela sem devolver.
6. Cancelamento pela barbearia sempre devolve o crédito e notifica o cliente.
7. Falta consome o crédito. Agendamento sem status 1 hora após o fim passa para `NAO_ATUALIZADO`.
8. A assinatura não cobre atendimento depois do fim do ciclo.
9. Créditos não usados expiram no fim do ciclo.
10. Assinante da unidade A usa a assinatura na unidade B.
11. Renovação antecipada começa no fim do ciclo atual, pelo preço atual do plano.
12. Assinatura cancelada vale até o fim do ciclo, e os agendamentos já feitos são mantidos.
13. Aviso ao cliente 7 dias antes e no vencimento; o admin vê o que vence na semana.
14. Lembrete 24h antes, uma única vez mesmo com 2 instâncias; sem permissão de push, aparece na área de notificações.
15. Cliente recebe 403 nos endpoints de contratação e não acessa dados de outro cliente.
16. O 6º SMS do dia para o mesmo número é recusado, assim como números fora do +55.
17. Exclusão pelo app e pela web anonimiza os dados, cancela agendamentos futuros e pede confirmação se houver assinatura ativa.
18. O relatório mostra caixa, produção e assinaturas por período, unidade, barbeiro e forma de pagamento.
19. App abaixo da versão mínima mostra a tela de atualização.
20. App aprovado nas lojas, com prazo de D-U-N-S e revisão no cronograma.

## Decisão
Os 20 critérios aceitos como estão, com duas mudanças:
- O item 20 (app aprovado nas lojas) fica para a fase com cliente (P08).
- Critérios novos, das decisões de 28/11/2026:
  21. Plano contratado em 31/01 gera ciclos 31/01–28/02, 28/02–31/03 e 31/03–30/04; atendimento no dia `fim` não é coberto.
  22. Duas contratações simultâneas para o mesmo cliente resultam em exatamente uma assinatura ativa.
  23. Um agendamento aceita um único pagamento válido; anulado o pagamento, outro pode ser registrado.
  24. Uma conta não consegue dois agendamentos com horários sobrepostos, nem parcialmente, pelo app ou pelo painel.
  25. Realocar um barbeiro com agendamentos futuros mostra o aviso; ao confirmar, eles são redistribuídos com preço mantido e cliente notificado, e os que não couberem vão para a lista de pendências.
  26. Encaixe fora da jornada ou em horário bloqueado só é salvo com confirmação, que fica na auditoria; encaixe sobreposto é sempre recusado.
  27. Assinatura com cancelamento agendado continua aceitando novos agendamentos até o fim do ciclo e não pode ser renovada; o admin consegue desfazer o cancelamento.
