package com.bladeflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestcontainer.class)
class MigracoesIT {

    @Autowired JdbcTemplate jdbc;

    @Test
    void deveAplicarABaseTecnicaNoPostgres18() {
        Integer versao =
                jdbc.queryForObject(
                        "SELECT current_setting('server_version_num')::int / 10000", Integer.class);
        assertThat(versao).isEqualTo(18);

        List<String> aplicadas =
                jdbc.queryForList(
                        "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank",
                        String.class);
        assertThat(aplicadas).containsExactly("1");
    }

    @Test
    void deveCriarAExtensaoParaRestricoesDeExclusao() {
        Integer extensoes =
                jdbc.queryForObject(
                        "SELECT count(*) FROM pg_extension WHERE extname = 'btree_gist'",
                        Integer.class);
        assertThat(extensoes).isEqualTo(1);
    }

    @Test
    void deveCriarAsTabelasTecnicas() {
        List<String> tabelas =
                jdbc.queryForList(
                        """
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_name IN ('shedlock', 'event_publication', 'auditoria', 'chave_idempotencia')
                        """,
                        String.class);
        assertThat(tabelas)
                .containsExactlyInAnyOrder(
                        "shedlock", "event_publication", "auditoria", "chave_idempotencia");
    }

    @Test
    void deveRecusarChaveDeIdempotenciaRepetidaParaOMesmoUsuario() {
        String insert =
                """
                INSERT INTO chave_idempotencia
                    (usuario_id, chave, operacao, hash_corpo, recurso_id, criado_em, expira_em)
                VALUES (1, '00000000-0000-0000-0000-000000000001', 'CRIAR_AGENDAMENTO',
                        repeat('a', 64), 10, now(), now() + interval '24 hours')
                """;
        jdbc.update(insert);
        try {
            assertThatThrownBy(() -> jdbc.update(insert))
                    .hasMessageContaining("uk_chave_idempotencia_usuario_chave");
        } finally {
            jdbc.update("DELETE FROM chave_idempotencia WHERE usuario_id = 1");
        }
    }
}
