# 0004 — Tempo: instantes em UTC, datas civis em São Paulo

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
A SPEC diz que todo fuso é America/Sao_Paulo. O Brasil não tem horário de verão desde 2019, mas ele pode voltar. Ciclos de assinatura são datas civis; agendamentos são momentos; jornadas são horas de parede.

## Decisão
- Momentos como `Instant` (Java) e `DATETIME(6)` em UTC (banco). JVM e JDBC em UTC (`-Duser.timezone=UTC`, `hibernate.jdbc.time_zone=UTC`).
- Datas civis como `LocalDate`/`DATE` no calendário de São Paulo; horas de parede como `LocalTime`/`TIME`, interpretadas em São Paulo.
- A API troca `OffsetDateTime` com o deslocamento de São Paulo e datas no formato `AAAA-MM-DD`.
- A hora sempre vem de um `Clock` injetado; `now()` sem relógio é proibido por ArchUnit. Constante única `Fuso.SAO_PAULO`.

## Alternativas consideradas
- **Guardar tudo no horário local de São Paulo**: quebra se o horário de verão voltar (horas repetidas ou inexistentes) e confunde as comparações com `expira_em`.
- **`TIMESTAMP` do MySQL**: limite em 2038 e conversão implícita pelo fuso da sessão.

## Consequências
- O "dia" de um agendamento é calculado convertendo o início para São Paulo (cobertura do ciclo, atendimentos no dia).
- Testes com relógio fixo; nenhum teste depende do fuso da máquina.

> **Nota (2026-11-28):** o banco passou a ser o PostgreSQL ([ADR-0011](0011-postgresql-e-invariantes-no-banco.md)). Instantes em `TIMESTAMPTZ`, sempre em UTC; a decisão deste ADR não muda.
