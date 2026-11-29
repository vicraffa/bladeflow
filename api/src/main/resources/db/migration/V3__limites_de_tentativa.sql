-- V3: estado dos limites de tentativa (Bucket4j sobre PostgreSQL, ADR-0016, P31).
-- Usada só pela biblioteca. A chave nunca leva dado pessoal: telefone e IP entram como hash.

CREATE TABLE bucket4j (
    id         VARCHAR(200) NOT NULL,
    state      BYTEA,
    expires_at BIGINT,
    CONSTRAINT pk_bucket4j PRIMARY KEY (id)
);
CREATE INDEX idx_bucket4j_expires_at ON bucket4j (expires_at);

COMMENT ON COLUMN bucket4j.id IS 'Finalidade + hash (ex.: login-telefone:<sha256>); sem telefone ou IP em claro';
COMMENT ON COLUMN bucket4j.expires_at IS 'Epoch em ms; linhas vencidas são apagadas por job';
