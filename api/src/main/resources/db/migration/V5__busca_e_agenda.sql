-- V5: busca de clientes pela recepção sem diferenciar acentos (ADR-0021, P34).
-- Sem índice por enquanto: a busca é por trecho ('%texto%'), que um índice B-tree não atende, e o
-- volume de uma barbearia é pequeno. Se precisar, entra pg_trgm com índice GIN.
CREATE EXTENSION IF NOT EXISTS unaccent;
