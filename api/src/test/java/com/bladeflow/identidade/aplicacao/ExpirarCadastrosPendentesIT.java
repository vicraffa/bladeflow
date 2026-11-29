package com.bladeflow.identidade.aplicacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Cadastro pelo app não confirmado expira em 1 hora; o resto fica (SPEC 5). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({
    PostgresTestcontainer.class,
    RelogioDeTeste.Config.class,
    com.bladeflow.identidade.CanalDeTeste.Config.class
})
class ExpirarCadastrosPendentesIT {

    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    @Autowired JdbcTemplate jdbc;
    @Autowired RelogioDeTeste relogio;
    @Autowired ExpirarCadastrosPendentes job;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
    }

    @Test
    void deveApagarSoOsCadastrosNaoConfirmadosComMaisDeUmaHora() {
        Instant agora = RelogioDeTeste.INICIO;
        long vencido = usuario("hash", false, agora.minus(Duration.ofMinutes(61)));
        jdbc.update(
                """
                INSERT INTO codigo_verificacao (usuario_id, telefone_destino, proposito, codigo_hash, expira_em, criado_em)
                SELECT id, telefone, 'CADASTRO', 'x', ?, ? FROM usuario WHERE id = ?
                """,
                Timestamp.from(agora),
                Timestamp.from(agora.minus(Duration.ofMinutes(61))),
                vencido);
        jdbc.update(
                "INSERT INTO aceite_termos (usuario_id, versao, aceito_em) VALUES (?, '2026-12', ?)",
                vencido,
                Timestamp.from(agora));
        long recente = usuario("hash", false, agora.minus(Duration.ofMinutes(30)));
        long confirmado = usuario("hash", true, agora.minus(Duration.ofDays(3)));
        long daRecepcao = usuario(null, false, agora.minus(Duration.ofDays(3)));

        job.executar();

        assertThat(existe(vencido)).isFalse();
        assertThat(existe(recente)).isTrue();
        assertThat(existe(confirmado)).isTrue();
        assertThat(existe(daRecepcao)).isTrue();
    }

    private long usuario(String senhaHash, boolean verificado, Instant criadoEm) {
        return jdbc.queryForObject(
                """
                INSERT INTO usuario (nome, telefone, senha_hash, telefone_verificado, criado_em)
                VALUES ('Pessoa de teste', ?, ?, ?, ?) RETURNING id
                """,
                Long.class,
                String.format("+55819%08d", SEQUENCIA.incrementAndGet()),
                senhaHash,
                verificado,
                Timestamp.from(criadoEm));
    }

    private boolean existe(long id) {
        return jdbc.queryForObject("SELECT count(*) FROM usuario WHERE id = ?", Integer.class, id)
                == 1;
    }
}
