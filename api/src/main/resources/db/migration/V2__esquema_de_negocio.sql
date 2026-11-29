-- V2: esquema de negócio (SPEC 5).
-- Garantias no banco: ADR-0011 (exclusão e índices únicos parciais). Convenções: docs/padroes/banco.md.
-- Decisões de modelo desta migration: P30 (encaixe, credito_devolvido_em, jornada sem sobreposição,
-- telefone nulo na anonimização).
-- Dia da semana: 1 a 7, ISO (1 = segunda), igual a java.time.DayOfWeek.

-- Intervalo [inicio, fim) de hora de parede, para impedir sobreposição de jornada e funcionamento.
CREATE TYPE intervalo_hora AS RANGE (subtype = time);

-- ============================================================================================
-- Identidade
-- ============================================================================================

CREATE TABLE usuario (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome                VARCHAR(120) NOT NULL,
    telefone            VARCHAR(20),
    senha_hash          VARCHAR(255),
    telefone_verificado BOOLEAN      NOT NULL DEFAULT false,
    ativo               BOOLEAN      NOT NULL DEFAULT true,
    criado_em           TIMESTAMPTZ  NOT NULL,
    anonimizado_em      TIMESTAMPTZ,
    CONSTRAINT ck_usuario_telefone_formato CHECK (telefone ~ '^\+55[1-9][0-9]{9,10}$'),
    CONSTRAINT ck_usuario_telefone_anonimizado CHECK (telefone IS NOT NULL OR anonimizado_em IS NOT NULL)
);
-- Telefone único entre contas verificadas e contas criadas pela recepção (sem senha). SPEC 5.
CREATE UNIQUE INDEX uk_usuario_telefone ON usuario (telefone)
    WHERE telefone_verificado OR senha_hash IS NULL;
COMMENT ON COLUMN usuario.telefone IS 'E.164, só +55. Nulo só em conta anonimizada (P30)';
COMMENT ON COLUMN usuario.senha_hash IS 'Argon2id. Nulo em cadastro pela recepção: primeiro acesso pela recuperação de senha';
COMMENT ON COLUMN usuario.anonimizado_em IS 'Preenchido na exclusão de conta: nome vira "Cliente excluído" e telefone vira nulo (P30)';

CREATE TABLE usuario_perfil (
    usuario_id BIGINT      NOT NULL,
    perfil     VARCHAR(30) NOT NULL,
    CONSTRAINT pk_usuario_perfil PRIMARY KEY (usuario_id, perfil),
    CONSTRAINT fk_usuario_perfil_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_usuario_perfil_perfil CHECK (perfil IN ('ADMIN', 'ATENDENTE', 'BARBEIRO', 'CLIENTE'))
);

CREATE TABLE codigo_verificacao (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id       BIGINT       NOT NULL,
    telefone_destino VARCHAR(20)  NOT NULL,
    proposito        VARCHAR(30)  NOT NULL,
    codigo_hash      VARCHAR(255) NOT NULL,
    expira_em        TIMESTAMPTZ  NOT NULL,
    tentativas       SMALLINT     NOT NULL DEFAULT 0,
    usado            BOOLEAN      NOT NULL DEFAULT false,
    criado_em        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_codigo_verificacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_codigo_verificacao_proposito CHECK (proposito IN ('CADASTRO', 'RECUPERACAO', 'TROCA_TELEFONE')),
    CONSTRAINT ck_codigo_verificacao_tentativas CHECK (tentativas BETWEEN 0 AND 5),
    CONSTRAINT ck_codigo_verificacao_telefone_formato CHECK (telefone_destino ~ '^\+55[1-9][0-9]{9,10}$')
);
CREATE INDEX idx_codigo_verificacao_usuario_proposito ON codigo_verificacao (usuario_id, proposito);
COMMENT ON COLUMN codigo_verificacao.codigo_hash IS 'HMAC-SHA256 do código de 6 dígitos com segredo do servidor (P19)';

CREATE TABLE token_renovacao (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT      NOT NULL,
    familia_id  UUID        NOT NULL,
    token_hash  CHAR(64)    NOT NULL,
    canal       VARCHAR(30) NOT NULL,
    expira_em   TIMESTAMPTZ NOT NULL,
    criado_em   TIMESTAMPTZ NOT NULL,
    usado_em    TIMESTAMPTZ,
    revogado_em TIMESTAMPTZ,
    CONSTRAINT uk_token_renovacao_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_token_renovacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_token_renovacao_canal CHECK (canal IN ('APP', 'PAINEL'))
);
CREATE INDEX idx_token_renovacao_usuario_id ON token_renovacao (usuario_id);
CREATE INDEX idx_token_renovacao_familia_id ON token_renovacao (familia_id);
COMMENT ON COLUMN token_renovacao.usado_em IS 'Rotação a cada uso; reutilização fora da janela de 30 s revoga a família (ADR-0013)';

-- ============================================================================================
-- Privacidade e notificação
-- ============================================================================================

CREATE TABLE aceite_termos (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT      NOT NULL,
    versao     VARCHAR(20) NOT NULL,
    aceito_em  TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_aceite_termos_usuario_versao UNIQUE (usuario_id, versao),
    CONSTRAINT fk_aceite_termos_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);

CREATE TABLE pedido_exclusao (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    telefone       VARCHAR(20) NOT NULL,
    usuario_id     BIGINT,
    origem         VARCHAR(30) NOT NULL,
    status         VARCHAR(30) NOT NULL,
    criado_em      TIMESTAMPTZ NOT NULL,
    processado_em  TIMESTAMPTZ,
    processado_por BIGINT,
    CONSTRAINT fk_pedido_exclusao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_pedido_exclusao_processado_por FOREIGN KEY (processado_por) REFERENCES usuario (id),
    CONSTRAINT ck_pedido_exclusao_origem CHECK (origem IN ('APP', 'WEB')),
    CONSTRAINT ck_pedido_exclusao_status CHECK (status IN ('RECEBIDO', 'CONCLUIDO', 'RECUSADO'))
);
CREATE INDEX idx_pedido_exclusao_usuario_id ON pedido_exclusao (usuario_id);
CREATE INDEX idx_pedido_exclusao_processado_por ON pedido_exclusao (processado_por);
CREATE INDEX idx_pedido_exclusao_status ON pedido_exclusao (status);
COMMENT ON COLUMN pedido_exclusao.usuario_id IS 'Nulo se nenhum usuário foi encontrado para o telefone informado';

CREATE TABLE dispositivo_push (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    token         VARCHAR(255) NOT NULL,
    plataforma    VARCHAR(30)  NOT NULL,
    atualizado_em TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_dispositivo_push_token UNIQUE (token),
    CONSTRAINT fk_dispositivo_push_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_dispositivo_push_plataforma CHECK (plataforma IN ('IOS', 'ANDROID'))
);
CREATE INDEX idx_dispositivo_push_usuario_id ON dispositivo_push (usuario_id);

CREATE TABLE notificacao (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    tipo          VARCHAR(30)  NOT NULL,
    chave         VARCHAR(120) NOT NULL,
    referencia_id BIGINT,
    titulo        VARCHAR(120) NOT NULL,
    corpo         VARCHAR(500) NOT NULL,
    lida          BOOLEAN      NOT NULL DEFAULT false,
    criada_em     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_notificacao_chave UNIQUE (chave),
    CONSTRAINT fk_notificacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_notificacao_tipo CHECK (tipo IN ('LEMBRETE_AGENDAMENTO', 'AVISO_VENCIMENTO', 'BARBEIRO_ALTERADO', 'AGENDAMENTO_CANCELADO'))
);
CREATE INDEX idx_notificacao_usuario_criada_em ON notificacao (usuario_id, criada_em);
COMMENT ON COLUMN notificacao.chave IS 'Fato que gerou o aviso (ex.: lembrete:<agendamentoId>:<inicio>); o mesmo fato notifica uma vez só (ADR-0012)';
COMMENT ON COLUMN notificacao.referencia_id IS 'Agendamento ou ciclo que originou o aviso; nulo para avisos gerais';
COMMENT ON COLUMN notificacao.corpo IS 'Sem dado pessoal no texto (CLAUDE.md)';

-- ============================================================================================
-- Cadastro
-- ============================================================================================

CREATE TABLE unidade (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome                            VARCHAR(80)  NOT NULL,
    endereco                        VARCHAR(200) NOT NULL,
    telefone                        VARCHAR(20)  NOT NULL,
    antecedencia_cancelamento_horas SMALLINT     NOT NULL,
    ativa                           BOOLEAN      NOT NULL DEFAULT true,
    CONSTRAINT ck_unidade_antecedencia CHECK (antecedencia_cancelamento_horas >= 0),
    CONSTRAINT ck_unidade_telefone_formato CHECK (telefone ~ '^\+55[1-9][0-9]{9,10}$')
);

CREATE TABLE horario_funcionamento (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unidade_id BIGINT   NOT NULL,
    dia_semana SMALLINT NOT NULL,
    abre       TIME     NOT NULL,
    fecha      TIME     NOT NULL,
    CONSTRAINT fk_horario_funcionamento_unidade FOREIGN KEY (unidade_id) REFERENCES unidade (id),
    CONSTRAINT ck_horario_funcionamento_dia_semana CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_funcionamento_intervalo CHECK (fecha > abre),
    CONSTRAINT ex_horario_funcionamento_intervalo EXCLUDE USING gist (
        unidade_id WITH =, dia_semana WITH =, intervalo_hora(abre, fecha, '[)') WITH &&
    )
);
CREATE INDEX idx_horario_funcionamento_unidade_id ON horario_funcionamento (unidade_id);

CREATE TABLE excecao_funcionamento (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unidade_id BIGINT       NOT NULL,
    data       DATE         NOT NULL,
    abre       TIME,
    fecha      TIME,
    motivo     VARCHAR(120) NOT NULL,
    CONSTRAINT uk_excecao_funcionamento_unidade_data UNIQUE (unidade_id, data),
    CONSTRAINT fk_excecao_funcionamento_unidade FOREIGN KEY (unidade_id) REFERENCES unidade (id),
    CONSTRAINT ck_excecao_funcionamento_horario CHECK (
        (abre IS NULL AND fecha IS NULL) OR (abre IS NOT NULL AND fecha IS NOT NULL AND fecha > abre)
    )
);
COMMENT ON COLUMN excecao_funcionamento.abre IS 'Nulo (com fecha nulo) = unidade fechada no dia';

CREATE TABLE servico (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome             VARCHAR(80)   NOT NULL,
    duracao_minutos  SMALLINT      NOT NULL,
    preco_referencia NUMERIC(10,2) NOT NULL,
    ativo            BOOLEAN       NOT NULL DEFAULT true,
    CONSTRAINT ck_servico_duracao CHECK (duracao_minutos > 0 AND duracao_minutos % 15 = 0),
    CONSTRAINT ck_servico_preco CHECK (preco_referencia >= 0)
);
COMMENT ON COLUMN servico.duracao_minutos IS 'Múltiplo de 15: a grade de horários é de 15 minutos (SPEC 4.1)';

CREATE TABLE barbeiro (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id BIGINT  NOT NULL,
    unidade_id BIGINT  NOT NULL,
    ativo      BOOLEAN NOT NULL DEFAULT true,
    CONSTRAINT uk_barbeiro_usuario_id UNIQUE (usuario_id),
    CONSTRAINT fk_barbeiro_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT fk_barbeiro_unidade FOREIGN KEY (unidade_id) REFERENCES unidade (id)
);
CREATE INDEX idx_barbeiro_unidade_id ON barbeiro (unidade_id);
COMMENT ON COLUMN barbeiro.unidade_id IS 'Unidade atual; o histórico de alocação sai da auditoria (P14)';

CREATE TABLE barbeiro_servico (
    barbeiro_id BIGINT        NOT NULL,
    servico_id  BIGINT        NOT NULL,
    preco       NUMERIC(10,2) NOT NULL,
    CONSTRAINT pk_barbeiro_servico PRIMARY KEY (barbeiro_id, servico_id),
    CONSTRAINT fk_barbeiro_servico_barbeiro FOREIGN KEY (barbeiro_id) REFERENCES barbeiro (id),
    CONSTRAINT fk_barbeiro_servico_servico FOREIGN KEY (servico_id) REFERENCES servico (id),
    CONSTRAINT ck_barbeiro_servico_preco CHECK (preco >= 0)
);
CREATE INDEX idx_barbeiro_servico_servico_id ON barbeiro_servico (servico_id);

CREATE TABLE jornada_barbeiro (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    barbeiro_id BIGINT   NOT NULL,
    dia_semana  SMALLINT NOT NULL,
    inicio      TIME     NOT NULL,
    fim         TIME     NOT NULL,
    CONSTRAINT fk_jornada_barbeiro_barbeiro FOREIGN KEY (barbeiro_id) REFERENCES barbeiro (id),
    CONSTRAINT ck_jornada_barbeiro_dia_semana CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_jornada_barbeiro_intervalo CHECK (fim > inicio),
    CONSTRAINT ex_jornada_barbeiro_intervalo EXCLUDE USING gist (
        barbeiro_id WITH =, dia_semana WITH =, intervalo_hora(inicio, fim, '[)') WITH &&
    )
);
CREATE INDEX idx_jornada_barbeiro_barbeiro_id ON jornada_barbeiro (barbeiro_id);
COMMENT ON TABLE jornada_barbeiro IS 'Várias linhas por dia (intervalos), sem sobreposição (P30); vale na unidade atual do barbeiro';

CREATE TABLE bloqueio (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    barbeiro_id BIGINT       NOT NULL,
    inicio      TIMESTAMPTZ  NOT NULL,
    fim         TIMESTAMPTZ  NOT NULL,
    motivo      VARCHAR(120) NOT NULL,
    criado_por  BIGINT       NOT NULL,
    criado_em   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT fk_bloqueio_barbeiro FOREIGN KEY (barbeiro_id) REFERENCES barbeiro (id),
    CONSTRAINT fk_bloqueio_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT ck_bloqueio_intervalo CHECK (fim > inicio)
);
CREATE INDEX idx_bloqueio_barbeiro_inicio ON bloqueio (barbeiro_id, inicio);
CREATE INDEX idx_bloqueio_criado_por ON bloqueio (criado_por);

CREATE TABLE cliente (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  BIGINT NOT NULL,
    observacoes VARCHAR(500),
    CONSTRAINT uk_cliente_usuario_id UNIQUE (usuario_id),
    CONSTRAINT fk_cliente_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
);
COMMENT ON COLUMN cliente.observacoes IS 'Observações da recepção. Não registrar dados de saúde (LGPD)';

-- ============================================================================================
-- Assinatura
-- ============================================================================================

CREATE TABLE plano (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome                     VARCHAR(80)   NOT NULL,
    preco                    NUMERIC(10,2) NOT NULL,
    duracao_meses            SMALLINT      NOT NULL,
    max_agendamentos_futuros SMALLINT      NOT NULL,
    ativo                    BOOLEAN       NOT NULL DEFAULT true,
    CONSTRAINT ck_plano_preco CHECK (preco > 0),
    CONSTRAINT ck_plano_duracao CHECK (duracao_meses > 0),
    CONSTRAINT ck_plano_max_futuros CHECK (max_agendamentos_futuros > 0)
);

CREATE TABLE plano_item (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plano_id             BIGINT   NOT NULL,
    servico_id           BIGINT   NOT NULL,
    quantidade_por_ciclo SMALLINT,
    CONSTRAINT uk_plano_item_plano_servico UNIQUE (plano_id, servico_id),
    CONSTRAINT fk_plano_item_plano FOREIGN KEY (plano_id) REFERENCES plano (id),
    CONSTRAINT fk_plano_item_servico FOREIGN KEY (servico_id) REFERENCES servico (id),
    CONSTRAINT ck_plano_item_quantidade CHECK (quantidade_por_ciclo IS NULL OR quantidade_por_ciclo > 0)
);
CREATE INDEX idx_plano_item_servico_id ON plano_item (servico_id);
COMMENT ON COLUMN plano_item.quantidade_por_ciclo IS 'Nulo = ilimitado (respeita o máximo de agendamentos futuros do plano)';

CREATE TABLE assinatura (
    id                         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cliente_id                 BIGINT      NOT NULL,
    plano_id                   BIGINT      NOT NULL,
    status                     VARCHAR(30) NOT NULL,
    data_base                  DATE        NOT NULL,
    contratada_por             BIGINT      NOT NULL,
    unidade_contratacao_id     BIGINT      NOT NULL,
    cancelamento_agendado_em   TIMESTAMPTZ,
    cancelamento_agendado_por  BIGINT,
    cancelada_em               TIMESTAMPTZ,
    cancelada_por              BIGINT,
    CONSTRAINT fk_assinatura_cliente FOREIGN KEY (cliente_id) REFERENCES cliente (id),
    CONSTRAINT fk_assinatura_plano FOREIGN KEY (plano_id) REFERENCES plano (id),
    CONSTRAINT fk_assinatura_contratada_por FOREIGN KEY (contratada_por) REFERENCES usuario (id),
    CONSTRAINT fk_assinatura_unidade_contratacao FOREIGN KEY (unidade_contratacao_id) REFERENCES unidade (id),
    CONSTRAINT fk_assinatura_cancelamento_agendado_por FOREIGN KEY (cancelamento_agendado_por) REFERENCES usuario (id),
    CONSTRAINT fk_assinatura_cancelada_por FOREIGN KEY (cancelada_por) REFERENCES usuario (id),
    CONSTRAINT ck_assinatura_status CHECK (status IN ('ATIVA', 'EXPIRADA', 'CANCELADA')),
    CONSTRAINT ck_assinatura_cancelamento_agendado CHECK (
        (cancelamento_agendado_em IS NULL) = (cancelamento_agendado_por IS NULL)
    ),
    CONSTRAINT ck_assinatura_cancelada CHECK (status <> 'CANCELADA' OR cancelada_em IS NOT NULL)
);
-- No máximo uma assinatura ativa por cliente (SPEC 4.4, P07).
CREATE UNIQUE INDEX uk_assinatura_cliente_ativo ON assinatura (cliente_id) WHERE status = 'ATIVA';
CREATE INDEX idx_assinatura_cliente_id ON assinatura (cliente_id);
CREATE INDEX idx_assinatura_plano_id ON assinatura (plano_id);
CREATE INDEX idx_assinatura_contratada_por ON assinatura (contratada_por);
CREATE INDEX idx_assinatura_unidade_contratacao_id ON assinatura (unidade_contratacao_id);
CREATE INDEX idx_assinatura_cancelamento_agendado_por ON assinatura (cancelamento_agendado_por);
CREATE INDEX idx_assinatura_cancelada_por ON assinatura (cancelada_por);
COMMENT ON COLUMN assinatura.data_base IS 'Data civil (São Paulo) da contratação; os ciclos são calculados a partir dela (SPEC 4.4)';
COMMENT ON COLUMN assinatura.cancelada_por IS 'Nulo quando o cancelamento foi efetivado pelo job no fim do ciclo';

CREATE TABLE ciclo_assinatura (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assinatura_id BIGINT        NOT NULL,
    numero        SMALLINT      NOT NULL,
    inicio        DATE          NOT NULL,
    fim           DATE          NOT NULL,
    preco_pago    NUMERIC(10,2) NOT NULL,
    CONSTRAINT uk_ciclo_assinatura_assinatura_numero UNIQUE (assinatura_id, numero),
    CONSTRAINT fk_ciclo_assinatura_assinatura FOREIGN KEY (assinatura_id) REFERENCES assinatura (id),
    CONSTRAINT ck_ciclo_assinatura_numero CHECK (numero > 0),
    CONSTRAINT ck_ciclo_assinatura_intervalo CHECK (fim > inicio),
    CONSTRAINT ck_ciclo_assinatura_preco CHECK (preco_pago > 0),
    CONSTRAINT ex_ciclo_assinatura_intervalo EXCLUDE USING gist (
        assinatura_id WITH =, daterange(inicio, fim, '[)') WITH &&
    )
);
COMMENT ON COLUMN ciclo_assinatura.fim IS 'Exclusivo: o ciclo vale de inicio até o dia anterior a fim (SPEC 4.4)';

CREATE TABLE saldo_ciclo (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    ciclo_id         BIGINT   NOT NULL,
    servico_id       BIGINT   NOT NULL,
    quantidade_total SMALLINT,
    quantidade_usada SMALLINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_saldo_ciclo_ciclo_servico UNIQUE (ciclo_id, servico_id),
    CONSTRAINT fk_saldo_ciclo_ciclo FOREIGN KEY (ciclo_id) REFERENCES ciclo_assinatura (id),
    CONSTRAINT fk_saldo_ciclo_servico FOREIGN KEY (servico_id) REFERENCES servico (id),
    CONSTRAINT ck_saldo_ciclo_total CHECK (quantidade_total IS NULL OR quantidade_total > 0),
    CONSTRAINT ck_saldo_ciclo_usada CHECK (
        quantidade_usada >= 0 AND (quantidade_total IS NULL OR quantidade_usada <= quantidade_total)
    )
);
CREATE INDEX idx_saldo_ciclo_servico_id ON saldo_ciclo (servico_id);
COMMENT ON COLUMN saldo_ciclo.quantidade_total IS 'Nulo = ilimitado';
COMMENT ON COLUMN saldo_ciclo.quantidade_usada IS 'Créditos reservados + usados; sobe por UPDATE condicional na reserva e desce na devolução';

-- ============================================================================================
-- Agenda
-- ============================================================================================

CREATE TABLE agendamento (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unidade_id          BIGINT        NOT NULL,
    cliente_id          BIGINT        NOT NULL,
    barbeiro_id         BIGINT,
    sem_preferencia     BOOLEAN       NOT NULL DEFAULT false,
    encaixe             BOOLEAN       NOT NULL DEFAULT false,
    inicio              TIMESTAMPTZ   NOT NULL,
    fim                 TIMESTAMPTZ   NOT NULL,
    status              VARCHAR(30)   NOT NULL,
    assinatura_id       BIGINT,
    desconto            NUMERIC(10,2) NOT NULL DEFAULT 0,
    motivo_desconto     VARCHAR(120),
    criado_por          BIGINT        NOT NULL,
    origem              VARCHAR(30)   NOT NULL,
    criado_em           TIMESTAMPTZ   NOT NULL,
    cancelado_por       BIGINT,
    cancelado_em        TIMESTAMPTZ,
    origem_cancelamento VARCHAR(30),
    motivo_cancelamento VARCHAR(30),
    CONSTRAINT fk_agendamento_unidade FOREIGN KEY (unidade_id) REFERENCES unidade (id),
    CONSTRAINT fk_agendamento_cliente FOREIGN KEY (cliente_id) REFERENCES cliente (id),
    CONSTRAINT fk_agendamento_barbeiro FOREIGN KEY (barbeiro_id) REFERENCES barbeiro (id),
    CONSTRAINT fk_agendamento_assinatura FOREIGN KEY (assinatura_id) REFERENCES assinatura (id),
    CONSTRAINT fk_agendamento_criado_por FOREIGN KEY (criado_por) REFERENCES usuario (id),
    CONSTRAINT fk_agendamento_cancelado_por FOREIGN KEY (cancelado_por) REFERENCES usuario (id),
    CONSTRAINT ck_agendamento_status CHECK (status IN ('AGENDADO', 'CONCLUIDO', 'CANCELADO', 'NAO_COMPARECEU', 'NAO_ATUALIZADO')),
    CONSTRAINT ck_agendamento_origem CHECK (origem IN ('APP', 'PAINEL')),
    CONSTRAINT ck_agendamento_origem_cancelamento CHECK (origem_cancelamento IS NULL OR origem_cancelamento IN ('APP', 'PAINEL')),
    CONSTRAINT ck_agendamento_motivo_cancelamento CHECK (motivo_cancelamento IS NULL OR motivo_cancelamento IN ('CLIENTE', 'BARBEARIA')),
    CONSTRAINT ck_agendamento_intervalo CHECK (fim > inicio),
    CONSTRAINT ck_agendamento_desconto CHECK (desconto >= 0),
    CONSTRAINT ck_agendamento_cancelamento CHECK (
        (status = 'CANCELADO') = (cancelado_em IS NOT NULL AND origem_cancelamento IS NOT NULL AND motivo_cancelamento IS NOT NULL)
    ),
    CONSTRAINT ck_agendamento_encaixe_pelo_painel CHECK (NOT encaixe OR origem = 'PAINEL'),
    -- Sem sobreposição de agendamentos ativos por barbeiro nem por conta (SPEC 6.2, ADR-0011).
    CONSTRAINT ex_agendamento_barbeiro EXCLUDE USING gist (
        barbeiro_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
    ) WHERE (status = 'AGENDADO'),
    CONSTRAINT ex_agendamento_cliente EXCLUDE USING gist (
        cliente_id WITH =, tstzrange(inicio, fim, '[)') WITH &&
    ) WHERE (status = 'AGENDADO')
);
CREATE INDEX idx_agendamento_barbeiro_inicio ON agendamento (barbeiro_id, inicio);
CREATE INDEX idx_agendamento_cliente_inicio ON agendamento (cliente_id, inicio);
CREATE INDEX idx_agendamento_unidade_inicio ON agendamento (unidade_id, inicio);
CREATE INDEX idx_agendamento_status_fim ON agendamento (status, fim);
CREATE INDEX idx_agendamento_assinatura_id ON agendamento (assinatura_id);
CREATE INDEX idx_agendamento_criado_por ON agendamento (criado_por);
CREATE INDEX idx_agendamento_cancelado_por ON agendamento (cancelado_por);
COMMENT ON COLUMN agendamento.barbeiro_id IS 'Nulo só quando a redistribuição não encontrou barbeiro (lista de pendências)';
COMMENT ON COLUMN agendamento.sem_preferencia IS 'Cliente escolheu "qualquer um" ou o agendamento foi redistribuído';
COMMENT ON COLUMN agendamento.encaixe IS 'Criado pelo painel fora das regras normais (P13); a confirmação fica na auditoria (P30)';
COMMENT ON COLUMN agendamento.fim IS 'Exclusivo: [inicio, fim)';

CREATE TABLE agendamento_item (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    agendamento_id       BIGINT        NOT NULL,
    servico_id           BIGINT        NOT NULL,
    preco_snapshot       NUMERIC(10,2) NOT NULL,
    duracao_snapshot     SMALLINT      NOT NULL,
    saldo_ciclo_id       BIGINT,
    credito_devolvido_em TIMESTAMPTZ,
    CONSTRAINT fk_agendamento_item_agendamento FOREIGN KEY (agendamento_id) REFERENCES agendamento (id),
    CONSTRAINT fk_agendamento_item_servico FOREIGN KEY (servico_id) REFERENCES servico (id),
    CONSTRAINT fk_agendamento_item_saldo_ciclo FOREIGN KEY (saldo_ciclo_id) REFERENCES saldo_ciclo (id),
    CONSTRAINT ck_agendamento_item_preco CHECK (preco_snapshot >= 0),
    CONSTRAINT ck_agendamento_item_duracao CHECK (duracao_snapshot > 0),
    CONSTRAINT ck_agendamento_item_devolucao CHECK (credito_devolvido_em IS NULL OR saldo_ciclo_id IS NOT NULL)
);
CREATE INDEX idx_agendamento_item_agendamento_id ON agendamento_item (agendamento_id);
CREATE INDEX idx_agendamento_item_servico_id ON agendamento_item (servico_id);
CREATE INDEX idx_agendamento_item_saldo_ciclo_id ON agendamento_item (saldo_ciclo_id);
COMMENT ON COLUMN agendamento_item.saldo_ciclo_id IS 'Nulo = item avulso; preenchido = coberto pela assinatura (crédito reservado na criação)';
COMMENT ON COLUMN agendamento_item.credito_devolvido_em IS 'Quando o crédito voltou ao saldo; nulo = reservado ou usado (P30)';

-- ============================================================================================
-- Pagamento
-- ============================================================================================

CREATE TABLE pagamento (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    unidade_id          BIGINT        NOT NULL,
    agendamento_id      BIGINT,
    ciclo_assinatura_id BIGINT,
    valor               NUMERIC(10,2) NOT NULL,
    gorjeta             NUMERIC(10,2) NOT NULL DEFAULT 0,
    forma               VARCHAR(30)   NOT NULL,
    registrado_por      BIGINT        NOT NULL,
    registrado_em       TIMESTAMPTZ   NOT NULL,
    anulado_em          TIMESTAMPTZ,
    anulado_por         BIGINT,
    motivo_anulacao     VARCHAR(200),
    CONSTRAINT fk_pagamento_unidade FOREIGN KEY (unidade_id) REFERENCES unidade (id),
    CONSTRAINT fk_pagamento_agendamento FOREIGN KEY (agendamento_id) REFERENCES agendamento (id),
    CONSTRAINT fk_pagamento_ciclo_assinatura FOREIGN KEY (ciclo_assinatura_id) REFERENCES ciclo_assinatura (id),
    CONSTRAINT fk_pagamento_registrado_por FOREIGN KEY (registrado_por) REFERENCES usuario (id),
    CONSTRAINT fk_pagamento_anulado_por FOREIGN KEY (anulado_por) REFERENCES usuario (id),
    CONSTRAINT ck_pagamento_alvo_unico CHECK (num_nonnulls(agendamento_id, ciclo_assinatura_id) = 1),
    CONSTRAINT ck_pagamento_forma CHECK (forma IN ('DINHEIRO', 'PIX', 'CARTAO')),
    CONSTRAINT ck_pagamento_valor CHECK (valor > 0),
    CONSTRAINT ck_pagamento_gorjeta CHECK (gorjeta >= 0),
    CONSTRAINT ck_pagamento_anulacao CHECK (
        (anulado_em IS NULL AND anulado_por IS NULL AND motivo_anulacao IS NULL)
        OR (anulado_em IS NOT NULL AND anulado_por IS NOT NULL AND motivo_anulacao IS NOT NULL)
    )
);
-- Um pagamento válido (não anulado) por agendamento e por ciclo (SPEC 4.5, P15).
CREATE UNIQUE INDEX uk_pagamento_agendamento_valido ON pagamento (agendamento_id) WHERE anulado_em IS NULL;
CREATE UNIQUE INDEX uk_pagamento_ciclo_valido ON pagamento (ciclo_assinatura_id) WHERE anulado_em IS NULL;
CREATE INDEX idx_pagamento_agendamento_id ON pagamento (agendamento_id);
CREATE INDEX idx_pagamento_ciclo_assinatura_id ON pagamento (ciclo_assinatura_id);
CREATE INDEX idx_pagamento_unidade_registrado_em ON pagamento (unidade_id, registrado_em);
CREATE INDEX idx_pagamento_registrado_por ON pagamento (registrado_por);
CREATE INDEX idx_pagamento_anulado_por ON pagamento (anulado_por);
COMMENT ON TABLE pagamento IS 'Nunca apagado: correção é auditada (P28) e lançamento errado é anulado';

-- ============================================================================================
-- FKs das tabelas técnicas da V1 para usuario
-- ============================================================================================

ALTER TABLE auditoria
    ADD CONSTRAINT fk_auditoria_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id);
ALTER TABLE chave_idempotencia
    ADD CONSTRAINT fk_chave_idempotencia_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id);
