# 0002 — Java 21 LTS, Spring Boot 4 e Maven

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
A SPEC pedia Java 17+ e Spring Boot. Projeto novo, sem legado.

## Decisão
Java 21 LTS, Spring Boot 4 (Spring Framework 7, Jakarta EE 11), Maven com Maven Wrapper. O Boot 4 exige Java 17 ou superior e suporta o 21.

## Alternativas consideradas
- **Java 25 LTS**: mais recente, mas o 21 tem ecossistema mais rodado (ferramentas, imagens base, exemplos) e suporte longo; a migração para o 25 é simples quando fizer sentido.
- **Spring Boot 3.5**: obrigaria a migrar para o 4 em pouco tempo.
- **Gradle**: builds incrementais mais rápidos, mas configuração em código e mais manutenção; o Maven é o padrão do ecossistema Spring.

## Consequências
- Records, pattern matching, text blocks e virtual threads disponíveis.
- As bibliotecas escolhidas precisam ser compatíveis com o Boot 4 (Jakarta EE 11); verificar antes de adicionar.
