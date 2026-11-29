-- V4: cadastro pelo app, código SMS e alerta do teto diário (ADR-0017, P32).

-- Alerta do sistema para o ADMIN (ex.: teto diário de SMS atingido).
ALTER TABLE notificacao DROP CONSTRAINT ck_notificacao_tipo;
ALTER TABLE notificacao ADD CONSTRAINT ck_notificacao_tipo CHECK (tipo IN (
    'LEMBRETE_AGENDAMENTO', 'AVISO_VENCIMENTO', 'BARBEIRO_ALTERADO', 'AGENDAMENTO_CANCELADO',
    'ALERTA_SISTEMA'));

-- Vale só o código mais recente do usuário para cada finalidade.
DROP INDEX idx_codigo_verificacao_usuario_proposito;
CREATE INDEX idx_codigo_verificacao_usuario_proposito
    ON codigo_verificacao (usuario_id, proposito, criado_em DESC);

-- Cadastro pelo app ainda sem código confirmado: achado pelo telefone e apagado após 1 hora (SPEC 5).
CREATE INDEX idx_usuario_cadastro_pendente_telefone ON usuario (telefone)
    WHERE NOT telefone_verificado AND senha_hash IS NOT NULL;
CREATE INDEX idx_usuario_cadastro_pendente_criado_em ON usuario (criado_em)
    WHERE NOT telefone_verificado AND senha_hash IS NOT NULL;
