package com.bladeflow.identidade;

import static org.assertj.core.api.Assertions.assertThat;

import com.bladeflow.PostgresTestcontainer;
import com.bladeflow.RelogioDeTeste;
import com.bladeflow.compartilhado.seguranca.Canal;
import com.bladeflow.identidade.aplicacao.CriarAdminInicial;
import com.bladeflow.identidade.aplicacao.EntrarNaConta;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Primeiro ADMIN criado pelas variáveis BLADEFLOW_ADMIN_INICIAL_* (ADR-0015). */
@SpringBootTest(
        properties = {
            "bladeflow.admin.inicial.nome=Ana Paula",
            "bladeflow.admin.inicial.telefone=(11) 98888-7777",
            "bladeflow.admin.inicial.senha=senha-do-admin"
        })
@ActiveProfiles("test")
@Import({PostgresTestcontainer.class, RelogioDeTeste.Config.class})
class AdminInicialIT {

    @Autowired JdbcTemplate jdbc;
    @Autowired CriarAdminInicial criarAdminInicial;
    @Autowired EntrarNaConta entrar;

    @Test
    void deveCriarOPrimeiroAdminUmaVezSoComPerfisEAuditoria() {
        criarAdminInicial.run(new DefaultApplicationArguments());

        Long id =
                jdbc.queryForObject(
                        "SELECT id FROM usuario WHERE telefone = '+5511988887777'", Long.class);
        List<String> perfis =
                jdbc.queryForList(
                        "SELECT perfil FROM usuario_perfil WHERE usuario_id = ? ORDER BY perfil",
                        String.class,
                        id);
        assertThat(perfis).containsExactly("ADMIN", "ATENDENTE");
        assertThat(
                        jdbc.queryForObject(
                                "SELECT count(*) FROM usuario_perfil WHERE perfil = 'ADMIN'",
                                Integer.class))
                .isEqualTo(1);
        assertThat(
                        jdbc.queryForObject(
                                """
                                SELECT count(*) FROM auditoria
                                WHERE entidade = 'usuario' AND entidade_id = ? AND acao = 'ADMIN_INICIAL_CRIADO'
                                  AND usuario_id IS NULL
                                """,
                                Integer.class,
                                id))
                .isEqualTo(1);
    }

    @Test
    void adminInicialDeveConseguirEntrar() {
        assertThat(
                        entrar.executar(
                                        "11988887777",
                                        "senha-do-admin",
                                        Canal.PAINEL,
                                        "203.0.113.10")
                                .tokenAcesso())
                .isNotBlank();
    }
}
