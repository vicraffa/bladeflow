# P26 — Campos e tabelas novos do modelo

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Sim

Campos que as regras decididas pressupõem. Todos estão na SPEC, seção 5.

## Itens originais
Cada item decorre de uma regra já decidida; a confirmação é a própria regra.

| Item | Por quê | Regra que exige | Confirmado |
|---|---|---|---|
| Agendamento: quem cancelou, origem, motivo | Decidir devolução de crédito | SPEC 4.3 | [x] |
| Agendamento/itens: preço e duração gravados | Preço varia por barbeiro e pode mudar | SPEC 4.1; P14 (preço mantido na redistribuição) | [x] |
| agendamento_item | Vários serviços no mesmo agendamento | SPEC 4.1 | [x] |
| Pagamento: unidade e quem registrou | Relatório por unidade e auditoria | SPEC 4.5; P15 | [x] |
| dispositivo_push | Enviar notificações | SPEC 3.2, 4.6 | [x] |
| notificacao | Área de notificações no app | SPEC 3.2, 4.6 | [x] |
| aceite_termos | Prova para LGPD | SPEC 7 | [x] |
| auditoria | Exigida na seção 7 | SPEC 7; CLAUDE.md | [x] |
| excecao_funcionamento | Feriados e horários especiais | SPEC 3.1 | [x] |
| Jornada com vários intervalos por dia | Almoço recorrente | SPEC 3.1 | [x] |
| usuario_perfil (N:N) | Dono que corta, barbeiro que é cliente | SPEC 3.1 | [x] |
| barbeiro_servico com preço | Serviços e preço por barbeiro | SPEC 3.1, 4.1 | [x] |
| plano.max_agendamentos_futuros | Limite configurável por plano | SPEC 4.4 | [x] |
| ciclo_assinatura e saldo_ciclo | Ciclo como entidade | SPEC 4.4; P06 | [x] |
| Remover fuso por unidade | Tudo em São Paulo | SPEC 6 | [x] |

## Incluídos pelas decisões de 28/11/2026
| Item | Origem |
|---|---|
| `plano.duracao_meses`; `assinatura.data_base`; `ciclo_assinatura.numero`, `inicio`/`fim` como DATE com fim exclusivo | P06 |
| `assinatura.cliente_ativo_id` (coluna gerada + `UNIQUE`) | P07 |
| `assinatura.cancelamento_agendado_em` / `_por` (em vez de status novo) | P03 |
| `agendamento.desconto`, `motivo_desconto`; `pagamento.gorjeta`, `anulado_em`, `anulado_por`, `motivo_anulacao` | P15 |
| `pagamento.agendamento_valido_id` e `ciclo_valido_id` (colunas geradas + `UNIQUE`: um pagamento válido por agendamento e por ciclo) | P15 |
| Removido `ciclo_assinatura.pagamento_id` (ligação só em `pagamento.ciclo_assinatura_id`) | P15 |
| `barbeiro.unidade_id`; `jornada_barbeiro` sem unidade | P14 |
| `agendamento.barbeiro_id` aceita nulo (só quando a redistribuição não acha barbeiro); `agendamento.sem_preferencia` | P14 |
| Removido `agendamento.para_quem` | P05 |

## Lacunas encontradas na revisão (incluídas)
| Item | Por quê |
|---|---|
| `usuario.telefone_unico` (coluna gerada + `UNIQUE`) | "Telefone único entre contas verificadas" exige índice único parcial, que o MySQL não tem. Inclui as contas criadas pela recepção (sem senha), senão o cliente poderia criar uma segunda conta no mesmo telefone. |
| Tabela `pedido_exclusao` | A página web pública de exclusão (exigida pelas lojas) precisa guardar os pedidos para a equipe atender e provar o atendimento. |

## Não bloqueiam (podem vir em migrations futuras)
- Registros de envio de SMS/WhatsApp (P19, P20). Já incluídos depois, na SPEC 1.10: `shedlock` (P21) e `token_renovacao` (P18). Produtos e caixa ficaram fora do MVP (P17).

## Encaixe (P13)
Decidido: todo encaixe tem cliente cadastrado (cadastro rápido pela recepção). `agendamento.cliente_id` continua obrigatório; nada muda no modelo.

> **Nota técnica (2026-11-28):** o banco passou a ser o PostgreSQL ([ADR-0011](../adr/0011-postgresql-e-invariantes-no-banco.md)). As colunas geradas + `UNIQUE` citadas aqui viraram índices únicos parciais, e a tabela do ShedLock fica no PostgreSQL. A decisão de negócio não muda.
