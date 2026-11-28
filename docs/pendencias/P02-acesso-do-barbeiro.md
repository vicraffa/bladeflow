# P02 — Acesso do barbeiro ao sistema

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
Decidido: entre as funcionalidades listadas, o barbeiro vê apenas o próprio faturamento. A atendente controla os status.

## Perguntas
1. O barbeiro vê a própria agenda do dia?
2. Ele precisa de login no painel, ou o faturamento dele é consultado pela atendente/admin?

## Proposta
Login simples com duas telas somente leitura: própria agenda do dia e próprio faturamento.

## Decisão
Proposta aceita. O barbeiro tem login simples no painel (perfil BARBEIRO) com duas telas somente leitura: a própria agenda do dia e o próprio faturamento (a visão de produção filtrada nele, ver P16). Não vê telefone de clientes nem agenda de colegas.
