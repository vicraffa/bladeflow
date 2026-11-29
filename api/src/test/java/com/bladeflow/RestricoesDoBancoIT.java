package com.bladeflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Garantias do esquema que valem mesmo se a aplicação falhar (ADR-0011, docs/padroes/testes.md,
 * "Restrições do banco"). SQL direto, sem caso de uso; cada teste é desfeito no fim.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
@Transactional
class RestricoesDoBancoIT {

    @Autowired JdbcTemplate jdbc;

    private int sequencia = 0;

    // ---------------------------------------------------------------- agendamento

    @Test
    void deveRecusarAgendamentosSobrepostosDoMesmoBarbeiro() {
        long unidade = unidade();
        long barbeiro = barbeiro(unidade);
        agendamento(unidade, cliente(), barbeiro, "10:00", "10:45", "AGENDADO");

        assertThatThrownBy(() ->
                        agendamento(unidade, cliente(), barbeiro, "10:30", "11:00", "AGENDADO"))
                .hasMessageContaining("ex_agendamento_barbeiro");
    }

    @Test
    void deveAceitarAgendamentosEncostadosNoMesmoBarbeiro() {
        long unidade = unidade();
        long barbeiro = barbeiro(unidade);
        agendamento(unidade, cliente(), barbeiro, "10:00", "10:30", "AGENDADO");

        assertThatCode(() ->
                        agendamento(unidade, cliente(), barbeiro, "10:30", "11:00", "AGENDADO"))
                .doesNotThrowAnyException();
    }

    @Test
    void deveIgnorarAgendamentoCanceladoNaSobreposicao() {
        long unidade = unidade();
        long barbeiro = barbeiro(unidade);
        agendamento(unidade, cliente(), barbeiro, "10:00", "10:45", "CANCELADO");

        assertThatCode(() ->
                        agendamento(unidade, cliente(), barbeiro, "10:00", "10:45", "AGENDADO"))
                .doesNotThrowAnyException();
    }

    @Test
    void deveAceitarAgendamentosSemBarbeiroNoMesmoHorario() {
        long unidade = unidade();
        agendamento(unidade, cliente(), null, "14:00", "14:45", "AGENDADO");

        assertThatCode(() -> agendamento(unidade, cliente(), null, "14:00", "14:45", "AGENDADO"))
                .doesNotThrowAnyException();
    }

    @Test
    void deveRecusarAgendamentosSobrepostosDaMesmaContaComBarbeirosDiferentes() {
        long unidade = unidade();
        long cliente = cliente();
        agendamento(unidade, cliente, barbeiro(unidade), "10:00", "10:45", "AGENDADO");

        assertThatThrownBy(() ->
                        agendamento(
                                unidade, cliente, barbeiro(unidade), "10:15", "10:45", "AGENDADO"))
                .hasMessageContaining("ex_agendamento_cliente");
    }

    @Test
    void deveRecusarEncaixeQueNaoVeioDoPainel() {
        long unidade = unidade();
        long criador = usuario(true, true);
        assertThatThrownBy(() ->
                        jdbc.update(
                                """
                                INSERT INTO agendamento (unidade_id, cliente_id, barbeiro_id, encaixe, inicio, fim,
                                    status, criado_por, origem, criado_em)
                                VALUES (?, ?, ?, true, '2026-12-04 10:00-03', '2026-12-04 10:30-03',
                                    'AGENDADO', ?, 'APP', now())
                                """,
                                unidade,
                                cliente(),
                                barbeiro(unidade),
                                criador))
                .hasMessageContaining("ck_agendamento_encaixe_pelo_painel");
    }

    // ---------------------------------------------------------------- assinatura

    @Test
    void deveRecusarSegundaAssinaturaAtivaDoCliente() {
        long cliente = cliente();
        long plano = plano();
        assinatura(cliente, plano, "ATIVA");

        assertThatThrownBy(() -> assinatura(cliente, plano, "ATIVA"))
                .hasMessageContaining("uk_assinatura_cliente_ativo");
    }

    @Test
    void deveAceitarAssinaturaAtivaComOutraExpirada() {
        long cliente = cliente();
        long plano = plano();
        assinatura(cliente, plano, "EXPIRADA");

        assertThatCode(() -> assinatura(cliente, plano, "ATIVA")).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarCiclosSobrepostosDaMesmaAssinatura() {
        long assinatura = assinatura(cliente(), plano(), "ATIVA");
        ciclo(assinatura, 1, "2026-01-31", "2026-02-28");

        assertThatThrownBy(() -> ciclo(assinatura, 2, "2026-02-27", "2026-03-31"))
                .hasMessageContaining("ex_ciclo_assinatura_intervalo");
    }

    @Test
    void deveRecusarSaldoUsadoAcimaDoTotal() {
        long ciclo = ciclo(assinatura(cliente(), plano(), "ATIVA"), 1, "2026-01-31", "2026-02-28");
        assertThatThrownBy(() ->
                        jdbc.update(
                                "INSERT INTO saldo_ciclo (ciclo_id, servico_id, quantidade_total, quantidade_usada) VALUES (?, ?, 4, 5)",
                                ciclo,
                                servico()))
                .hasMessageContaining("ck_saldo_ciclo_usada");
    }

    // ---------------------------------------------------------------- pagamento

    @Test
    void deveRecusarSegundoPagamentoValidoDoAgendamento() {
        long unidade = unidade();
        long agendamento =
                agendamento(unidade, cliente(), barbeiro(unidade), "09:00", "09:30", "CONCLUIDO");
        pagamento(unidade, agendamento);

        assertThatThrownBy(() -> pagamento(unidade, agendamento))
                .hasMessageContaining("uk_pagamento_agendamento_valido");
    }

    @Test
    void deveAceitarNovoPagamentoDepoisDeAnularOAnterior() {
        long unidade = unidade();
        long agendamento =
                agendamento(unidade, cliente(), barbeiro(unidade), "09:00", "09:30", "CONCLUIDO");
        long primeiro = pagamento(unidade, agendamento);
        jdbc.update(
                "UPDATE pagamento SET anulado_em = now(), anulado_por = ?, motivo_anulacao = 'Lançado errado' WHERE id = ?",
                usuario(true, true),
                primeiro);

        assertThatCode(() -> pagamento(unidade, agendamento)).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarPagamentoSemAlvoOuComDoisAlvos() {
        long unidade = unidade();
        long registrador = usuario(true, true);
        String insert =
                """
                INSERT INTO pagamento (unidade_id, agendamento_id, ciclo_assinatura_id, valor, forma,
                    registrado_por, registrado_em)
                VALUES (?, NULL, NULL, 45.00, 'PIX', ?, now())
                """;

        assertThatThrownBy(() -> jdbc.update(insert, unidade, registrador))
                .hasMessageContaining("ck_pagamento_alvo_unico");
    }

    // ---------------------------------------------------------------- usuário e cadastro

    @Test
    void deveRecusarTelefoneRepetidoEntreContasVerificadas() {
        String telefone = "+5511987650001";
        usuario(telefone, true, true);

        assertThatThrownBy(() -> usuario(telefone, true, true))
                .hasMessageContaining("uk_usuario_telefone");
    }

    @Test
    void deveAceitarTelefoneDeCadastroAindaNaoVerificado() {
        String telefone = "+5511987650002";
        usuario(telefone, true, true);

        assertThatCode(() -> usuario(telefone, false, true)).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarTelefoneNuloSemAnonimizacao() {
        assertThatThrownBy(() ->
                        jdbc.update(
                                "INSERT INTO usuario (nome, telefone, criado_em) VALUES ('Sem telefone', NULL, now())"))
                .hasMessageContaining("ck_usuario_telefone_anonimizado");
    }

    @Test
    void deveRecusarJornadaSobrepostaNoMesmoDia() {
        long barbeiro = barbeiro(unidade());
        jornada(barbeiro, 5, "08:00", "12:00");

        assertThatThrownBy(() -> jornada(barbeiro, 5, "11:00", "17:00"))
                .hasMessageContaining("ex_jornada_barbeiro_intervalo");
    }

    @Test
    void deveAceitarJornadaEncostadaNoMesmoDia() {
        long barbeiro = barbeiro(unidade());
        jornada(barbeiro, 5, "08:00", "12:00");

        assertThatCode(() -> jornada(barbeiro, 5, "13:00", "17:00")).doesNotThrowAnyException();
        assertThatCode(() -> jornada(barbeiro, 5, "12:00", "13:00")).doesNotThrowAnyException();
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM jornada_barbeiro WHERE barbeiro_id = ?",
                                Integer.class,
                                barbeiro))
                .isEqualTo(3);
    }

    // ---------------------------------------------------------------- dados de apoio

    private String proximoTelefone() {
        return String.format("+55119%08d", ++sequencia);
    }

    private long usuario(boolean verificado, boolean comSenha) {
        return usuario(proximoTelefone(), verificado, comSenha);
    }

    private long usuario(String telefone, boolean verificado, boolean comSenha) {
        return jdbc.queryForObject(
                "INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, criado_em)"
                        + " VALUES ('Pessoa de teste', ?, ?, ?, now()) RETURNING id",
                Long.class,
                telefone,
                comSenha ? "hash" : null,
                verificado);
    }

    private long unidade() {
        return jdbc.queryForObject(
                "INSERT INTO unidade (nome, endereco, telefone, antecedencia_cancelamento_horas)"
                        + " VALUES ('Centro', 'Rua A, 1', '+551130000000', 3) RETURNING id",
                Long.class);
    }

    private long barbeiro(long unidade) {
        return jdbc.queryForObject(
                "INSERT INTO barbeiro (usuario_id, unidade_id) VALUES (?, ?) RETURNING id",
                Long.class,
                usuario(true, true),
                unidade);
    }

    private long cliente() {
        return jdbc.queryForObject(
                "INSERT INTO cliente (usuario_id) VALUES (?) RETURNING id",
                Long.class,
                usuario(true, true));
    }

    private long servico() {
        return jdbc.queryForObject(
                "INSERT INTO servico (nome, duracao_minutos, preco_referencia) VALUES ('Corte', 30, 40.00) RETURNING id",
                Long.class);
    }

    private long plano() {
        return jdbc.queryForObject(
                "INSERT INTO plano (nome, preco, duracao_meses, max_agendamentos_futuros)"
                        + " VALUES ('Clube Mensal', 139.90, 1, 2) RETURNING id",
                Long.class);
    }

    private long assinatura(long cliente, long plano, String status) {
        boolean cancelada = status.equals("CANCELADA");
        return jdbc.queryForObject(
                """
                INSERT INTO assinatura (cliente_id, plano_id, status, data_base, contratada_por,
                    unidade_contratacao_id, cancelada_em)
                VALUES (?, ?, ?, '2026-01-31', ?, ?, ?) RETURNING id
                """,
                Long.class,
                cliente,
                plano,
                status,
                usuario(true, true),
                unidade(),
                cancelada ? java.sql.Timestamp.valueOf("2026-02-28 00:00:00") : null);
    }

    private long ciclo(long assinatura, int numero, String inicio, String fim) {
        return jdbc.queryForObject(
                "INSERT INTO ciclo_assinatura (assinatura_id, numero, inicio, fim, preco_pago)"
                        + " VALUES (?, ?, ?::date, ?::date, 139.90) RETURNING id",
                Long.class,
                assinatura,
                numero,
                inicio,
                fim);
    }

    private long agendamento(
            long unidade, long cliente, Long barbeiro, String inicio, String fim, String status) {
        boolean cancelado = status.equals("CANCELADO");
        return jdbc.queryForObject(
                """
                INSERT INTO agendamento (unidade_id, cliente_id, barbeiro_id, inicio, fim, status,
                    criado_por, origem, criado_em, cancelado_em, origem_cancelamento, motivo_cancelamento)
                VALUES (?, ?, ?, ('2026-12-04 ' || ? || '-03')::timestamptz, ('2026-12-04 ' || ? || '-03')::timestamptz,
                    ?, ?, 'PAINEL', now(), ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                unidade,
                cliente,
                barbeiro,
                inicio,
                fim,
                status,
                usuario(true, true),
                cancelado ? java.sql.Timestamp.valueOf("2026-12-03 18:00:00") : null,
                cancelado ? "PAINEL" : null,
                cancelado ? "CLIENTE" : null);
    }

    private long pagamento(long unidade, long agendamento) {
        return jdbc.queryForObject(
                """
                INSERT INTO pagamento (unidade_id, agendamento_id, valor, forma, registrado_por, registrado_em)
                VALUES (?, ?, 45.00, 'PIX', ?, now()) RETURNING id
                """,
                Long.class,
                unidade,
                agendamento,
                usuario(true, true));
    }

    private void jornada(long barbeiro, int diaSemana, String inicio, String fim) {
        jdbc.update(
                "INSERT INTO jornada_barbeiro (barbeiro_id, dia_semana, inicio, fim)"
                        + " VALUES (?, ?, ?::time, ?::time)",
                barbeiro,
                diaSemana,
                inicio,
                fim);
    }
}
