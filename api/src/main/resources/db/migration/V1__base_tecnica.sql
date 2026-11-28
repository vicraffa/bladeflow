-- V1: base técnica. O esquema de negócio (SPEC 5) entra na V2.
-- Convenções em docs/padroes/banco.md; decisões em ADR-0007, ADR-0011, ADR-0012 e P28.

-- Necessária às restrições de exclusão (EXCLUDE USING gist) por igualdade + intervalo (ADR-0011).
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ShedLock: execução única dos jobs (P21). DDL oficial do ShedLock para PostgreSQL;
-- os horários vêm do próprio banco (usingDbTime), por isso TIMESTAMP sem fuso.
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL,
    lock_until TIMESTAMP    NOT NULL,
    locked_at  TIMESTAMP    NOT NULL,
    locked_by  VARCHAR(255) NOT NULL,
    CONSTRAINT pk_shedlock PRIMARY KEY (name)
);

-- Registro de publicação de eventos do Spring Modulith (ADR-0007).
-- Copiado de spring-modulith-events-jdbc 2.2.0, schemas/v2/schema-postgresql.sql
-- (estrutura atual; spring.modulith.events.jdbc.use-legacy-structure desligado).
CREATE TABLE event_publication (
    id                     UUID                     NOT NULL,
    listener_id            TEXT                     NOT NULL,
    event_type             TEXT                     NOT NULL,
    serialized_event       TEXT                     NOT NULL,
    publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date        TIMESTAMP WITH TIME ZONE,
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id)
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);

-- Auditoria das alterações de agenda, assinatura e pagamento, na mesma transação (CLAUDE.md, P28).
-- A FK de usuario_id para usuario entra na V2, junto com a tabela usuario.
CREATE TABLE auditoria (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entidade    VARCHAR(60)  NOT NULL,
    entidade_id BIGINT       NOT NULL,
    acao        VARCHAR(60)  NOT NULL,
    antes       JSONB,
    depois      JSONB,
    motivo      VARCHAR(200),
    usuario_id  BIGINT,
    ocorrido_em TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_auditoria_entidade_entidade_id_ocorrido_em ON auditoria (entidade, entidade_id, ocorrido_em);
CREATE INDEX idx_auditoria_usuario_id ON auditoria (usuario_id);

COMMENT ON COLUMN auditoria.antes IS 'Snapshot antes da alteração: campos de negócio e ids, sem dado pessoal';
COMMENT ON COLUMN auditoria.depois IS 'Snapshot depois da alteração: campos de negócio e ids, sem dado pessoal';
COMMENT ON COLUMN auditoria.motivo IS 'Motivo informado; obrigatório na correção de pagamento (P28). Sem dado pessoal';
COMMENT ON COLUMN auditoria.usuario_id IS 'Usuário autenticado que fez a alteração; nulo só em alteração feita por job (P28)';

-- Idempotency-Key dos POST de criação (ADR-0012). Guarda só o id do recurso criado.
-- A FK de usuario_id para usuario entra na V2.
CREATE TABLE chave_idempotencia (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT      NOT NULL,
    chave      UUID        NOT NULL,
    operacao   VARCHAR(60) NOT NULL,
    hash_corpo CHAR(64)    NOT NULL,
    recurso_id BIGINT      NOT NULL,
    criado_em  TIMESTAMPTZ NOT NULL,
    expira_em  TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_chave_idempotencia_usuario_chave UNIQUE (usuario_id, chave)
);
CREATE INDEX idx_chave_idempotencia_expira_em ON chave_idempotencia (expira_em);

COMMENT ON COLUMN chave_idempotencia.hash_corpo IS 'SHA-256 do corpo da requisição; outro corpo com a mesma chave gera CHAVE_IDEMPOTENCIA_REUTILIZADA';
COMMENT ON COLUMN chave_idempotencia.expira_em IS 'criado_em + 24 h; limpeza diária por job';
